package schneiderlab.tools.radialprojection.imageprocessor.core.createsideview;

import ij.IJ;
import ij.ImagePlus;
import ij.io.FileSaver;
import ij.measure.Calibration;
import ij.process.ImageConverter;
import ij.process.StackConverter;
import io.scif.formats.tiff.TiffSaver;
import io.scif.services.DatasetIOService;
import net.imagej.Dataset;
import net.imagej.ImgPlus;
import net.imagej.axis.Axes;
import net.imagej.axis.AxisType;
import net.imagej.axis.CalibratedAxis;
import net.imagej.axis.DefaultLinearAxis;
import net.imagej.ops.OpService;
import net.imglib2.*;
import net.imglib2.img.Img;
import net.imglib2.img.array.ArrayImgFactory;
import net.imglib2.img.display.imagej.ImageJFunctions;
import net.imglib2.interpolation.randomaccess.NLinearInterpolatorFactory;
import net.imglib2.realtransform.AffineTransform3D;
import net.imglib2.realtransform.RealViews;
import net.imglib2.type.numeric.RealType;
import net.imglib2.type.numeric.integer.UnsignedShortType;
import net.imglib2.type.numeric.real.FloatType;
import net.imglib2.view.IntervalView;
import net.imglib2.view.Views;
import org.scijava.Context;
import org.scijava.convert.ConvertService;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.nio.file.Path;
import java.util.ArrayList;

import static ij.IJ.debugMode;

public class CreateSideView <T extends RealType<T>>{
    private final ImgPlus<T> imgPlusInput;
    private final Context context;
    private double targetXYpixelSize;
    private double targetZpixelSize;
    private String unit;
    private ImgPlus<UnsignedShortType> imgPlusOutput;
    private final OpService ops;

    public CreateSideView(Context context,
                          ImgPlus<T> imgPlusInput) {
//        this.filePath = filePath;
        this.imgPlusInput = imgPlusInput;
        this.context = context;
//        this.targetXYpixelSize= targetXYpixelSize;
//        this.targetZpixelSize=targetZpixelSize;
        this.ops = context.service(OpService.class);
    }

    public double getTargetXYpixelSize() {
        return targetXYpixelSize;
    }

    public double getTargetZpixelSize() {
        return targetZpixelSize;
    }

    public String getUnit() {
        return unit;
    }

    public void setImgPlusOutput(ImgPlus<UnsignedShortType> imgPlusOutput) {
        this.imgPlusOutput = imgPlusOutput;
    }

    private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);
    private int currentProgress;
    private final double totalNumberOfSteps=8;

    public void setNewProgressValue(int newProgressValue) {
        int previousProgress = this.currentProgress;
        this.currentProgress = newProgressValue;
        this.pcs.firePropertyChange("progress", previousProgress, currentProgress);
    }

    public void addPropertyChangeListener(PropertyChangeListener listener) {
        this.pcs.addPropertyChangeListener(listener);
    }

    public void removePropertyChangeListener(PropertyChangeListener listener) {
        this.pcs.removePropertyChangeListener(listener);
    }

    public ImgPlus<UnsignedShortType> process() {
        setNewProgressValue((int)(1*(100/totalNumberOfSteps))); // update ProgressBar
        ImgPlus<T> imgPlus = this.imgPlusInput;

        // split the channels
        int channelDim = imgPlus.dimensionIndex(Axes.CHANNEL);
        boolean hasChannels = (channelDim >= 0);
        long numChannels = hasChannels ? imgPlus.dimension(channelDim) : 1;
        setNewProgressValue((int)(2*(100/totalNumberOfSteps))); // update ProgressBar
        // container for post-processed channels
//        ArrayList<RandomAccessibleInterval<UnsignedShortType>> processedChannels = new ArrayList<>();
        // debugging
        if (debugMode){
            for (int d = 0; d < imgPlus.numDimensions(); d++) {
                AxisType axis = imgPlus.axis(d).type();
                String axisName = axis.getLabel();  // Returns "X", "Y", "Z", "Channel", "Time", etc.
                double scale = imgPlus.averageScale(d);  // Pixel spacing for this axis
                String unit = imgPlus.axis(d).unit();    // Unit (e.g., "mm", "µm", "s")

                System.err.println(
                        "Dimension " + d + ": " +
                                "Type = " + axisName + ", " +
                                "Size = " + imgPlus.dimension(d) + ", " +
                                "Scale = " + scale + " " + unit
                );
            }
        }
        // get the dimension index:
        int xDim = imgPlus.dimensionIndex(Axes.X);
        int yDim = imgPlus.dimensionIndex(Axes.Y);
        int zDim = imgPlus.dimensionIndex(Axes.Z);
        setNewProgressValue((int)(3*(100/totalNumberOfSteps))); // update ProgressBar
        // get the spatial dimension size
        long width = imgPlus.dimension(xDim);
        long height = imgPlus.dimension(yDim);
        long depth = imgPlus.dimension(zDim);
        // get the pixelSize
        this.targetXYpixelSize = imgPlus.averageScale(xDim);
        this.targetZpixelSize = this.targetXYpixelSize;
        this.unit = imgPlus.axis(xDim).unit();
        setNewProgressValue((int)(4*(100/totalNumberOfSteps))); // update ProgressBar
        // Go through each channel and process
        setNewProgressValue((int)(5*(100/totalNumberOfSteps))); // update ProgressBar
        //
        ImgPlus<UnsignedShortType> outputImgPlus = null;

        // perform create-side-view using reslice
        ConvertService convertService = context.getService(ConvertService.class);
        ImagePlus imagePlusInput = convertService.convert(imgPlusInput, ImagePlus.class);
        CreateOrthogonalView createOrthogonalView;
        if(imagePlusInput.getWidth() < imagePlusInput.getHeight()){
            createOrthogonalView = new CreateOrthogonalView(StartAt.TOP,imagePlusInput);
        } else {
            createOrthogonalView = new CreateOrthogonalView(StartAt.LEFT,imagePlusInput);
        }
        ImagePlus sideView = createOrthogonalView.getOrthogonalView();
        StackConverter stackConverter = new StackConverter(sideView);
        stackConverter.convertToGray16();
        imagePlusInput=null;
        System.gc();
        Dataset ds = convertService.convert(sideView, Dataset.class);
        imgPlusOutput = (ImgPlus<UnsignedShortType>) ds.getImgPlus();
        return imgPlusOutput;
    }

    private static ImgPlus<UnsignedShortType> imagePlusToUnsignedShortType(ImagePlus imp){
        // 1. Capture Calibration FIRST before any bit-depth conversion can alter it
        Calibration cal = imp.getCalibration().copy();
        String title = imp.getTitle();
        String spatialUnit = cal.getUnit();
        // convert to gray16 type
        if (imp.getType() != ImagePlus.GRAY16) {
            if (imp.getStackSize() > 1) {
                new StackConverter(imp).convertToGray16();
            } else {
                new ImageConverter(imp).convertToGray16();
            }
        }
        // 3. Wrap ImagePlus to Img<UnsignedShortType>
        Img<UnsignedShortType> img = ImageJFunctions.wrapShort(imp);

        // 4. Explicitly build CalibratedAxis objects (AxisType + Unit + Scale in one step)
        int nDims = img.numDimensions();
        CalibratedAxis[] axes = new CalibratedAxis[nDims];

        axes[0] = new DefaultLinearAxis(Axes.X, spatialUnit, cal.pixelWidth);
        axes[1] = new DefaultLinearAxis(Axes.Y, spatialUnit, cal.pixelHeight);

        int axisIdx = 2;
        if (imp.getNChannels() > 1 && axisIdx < nDims) {
            axes[axisIdx++] = new DefaultLinearAxis(Axes.CHANNEL, "", 1.0);
        }
        if (imp.getNSlices() > 1 && axisIdx < nDims) {
            axes[axisIdx++] = new DefaultLinearAxis(Axes.Z, spatialUnit, cal.pixelDepth);
        }
        if (imp.getNFrames() > 1 && axisIdx < nDims) {
            axes[axisIdx++] = new DefaultLinearAxis(Axes.TIME, cal.getTimeUnit(), cal.frameInterval);
        }

        // 5. Construct ImgPlus with explicit CalibratedAxis array
        ImgPlus<UnsignedShortType> imgPlus = new ImgPlus<>(img, title, axes);

        return imgPlus;
    }

    private static ImgPlus<UnsignedShortType>
    createImgPlusFrom3DChannels (RandomAccessibleInterval<UnsignedShortType> channel1){
        // Assign axis types
        AxisType[] axisTypes = new AxisType[] {
                Axes.X, Axes.Y,  Axes.CHANNEL, Axes.Z
        };
        long x = channel1.dimension(0);
        long y = channel1.dimension(1);
        long z = channel1.dimension(2);
        long c = 2; // TODO: the number of channels should not be a hard coded number, no flexibility for future extension
        long[] dims = new long[] { x, y, c, z};
        Img<UnsignedShortType> img = new ArrayImgFactory<>(new UnsignedShortType()).create(dims);
        ImgPlus<UnsignedShortType> imgPlus = new ImgPlus<>(img);
        for (int i = 0; i < axisTypes.length; i++) {
            imgPlus.setAxis(new DefaultLinearAxis(axisTypes[i]), i);
        }
        return imgPlus;
    }

    public static void copyToChannel(RandomAccessibleInterval<UnsignedShortType> source, ImgPlus<UnsignedShortType> imgPlus, int channelPosition) {
        int channelDim = imgPlus.dimensionIndex(Axes.CHANNEL);
        // Get a view of just the desired channel
        RandomAccessibleInterval<UnsignedShortType> desiredChannel =
                Views.hyperSlice(imgPlus, channelDim, channelPosition);
        // Calculate min/max from source
        double[] minMax = getMinMax(source); // Use the min/max calculation method from earlier
        // Use cursors for efficient iteration
        Cursor<UnsignedShortType> srcCursor = Views.flatIterable(source).cursor();
        Cursor<UnsignedShortType> destCursor = Views.flatIterable(desiredChannel).cursor();
        // loop and copy data
        while (srcCursor.hasNext()) {
            destCursor.next().set(srcCursor.next());
        }
        // Update display range for channel
        imgPlus.setChannelMinimum(channelPosition, minMax[0]);
        imgPlus.setChannelMaximum(channelPosition, minMax[1]);
    }

    // Helper method to get min/max values
    private static double[] getMinMax(RandomAccessibleInterval<UnsignedShortType> image) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;

        for (UnsignedShortType pixel : Views.flatIterable(image)) {
            int val = pixel.get();
            min = Math.min(min, val);
            max = Math.max(max, val);
        }

        return new double[]{min, max};
    }

}