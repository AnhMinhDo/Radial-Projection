package schneiderlab.tools.radialprojection.imageprocessor.core.segmentation;

import net.imagej.ImgPlus;
import net.imagej.axis.Axes;
import net.imagej.axis.AxisType;
import net.imagej.axis.CalibratedAxis;
import net.imagej.ops.OpService;
import net.imglib2.RandomAccessibleInterval;
import net.imglib2.img.Img;
import net.imglib2.img.ImgView;
import net.imglib2.img.array.ArrayImgFactory;
import net.imglib2.img.display.imagej.ImageJFunctions;
import net.imglib2.loops.LoopBuilder;
import net.imglib2.type.numeric.integer.UnsignedShortType;
import net.imglib2.view.Views;
import org.scijava.Context;
import org.scijava.plugin.Parameter;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.io.IOException;
import java.util.ArrayList;

import static ij.IJ.debugMode;

public class CreateHybridStack {
    private ImgPlus<UnsignedShortType> imgPlus;
    private final int weightLignin;
    private final int weightCellulose;
    private final Context context;
    private final int windowSize;
    private final double sigmaValueForGaussianFilter;
    private final double radius;
    private ImgPlus<UnsignedShortType> hybridNonSmoothedStack;
    private ImgPlus<UnsignedShortType> hybridSmoothedStack;
    private int smoothedStackWidth;
    private int smoothedStackHeight;
    private int smoothedStackSlicesNumber;
    private int currentProgress;
    private ImgPlus<UnsignedShortType> lignin;
    private ImgPlus<UnsignedShortType> cellulose;

    @Parameter
    private final OpService ops;

    public CreateHybridStack(Context context,
                             ImgPlus<UnsignedShortType> input,
                             int weight,
                             int windowSize,
                             double sigmaValueForGaussianFilter,
                             double radius) {
        this.imgPlus = input;
        this.weightCellulose = weight;
        this.weightLignin = 100-weight;
        this.context = context;
        this.ops = context.service(OpService.class);
        this.windowSize = windowSize;
        this.sigmaValueForGaussianFilter = sigmaValueForGaussianFilter;
        this.radius= radius;
    }

    private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);

    public void addPropertyChangeListener(PropertyChangeListener listener) {
        this.pcs.addPropertyChangeListener(listener);
    }
    public void removePropertyChangeListener(PropertyChangeListener listener) {
        this.pcs.removePropertyChangeListener(listener);
    }
    public int getCurrentProgress() {
        return this.currentProgress;
    }

    public void setNewCurrentProgress(int newCurrentProgress) {
        int previousProgress = this.currentProgress;
        this.currentProgress = newCurrentProgress;
        this.pcs.firePropertyChange("progress", previousProgress, currentProgress);
    }

    public ImgPlus<UnsignedShortType> getHybridNonSmoothedStack() {
        return hybridNonSmoothedStack;
    }

    public double getRadius() { return radius; }

    public ImgPlus<UnsignedShortType> getSmoothedStack() {return hybridSmoothedStack;}

    public int getSmoothedStackWidth() {return smoothedStackWidth;}

    public int getSmoothedStackHeight() {return smoothedStackHeight;}
    public int getSmoothedStackSlicesNumber() {return smoothedStackSlicesNumber;}

    public ImgPlus<UnsignedShortType> getLignin() { return lignin;}

    public ImgPlus<UnsignedShortType> getCellulose() {return cellulose;}

    /**
     * Copy the calibrated axes (scale + unit) of the input image, skipping the channel axis.
     * Views.hyperSlice keeps the remaining dimensions in their original order, so these axes
     * line up with the single-channel slices.
     */
    private CalibratedAxis[] axesWithoutChannel(int channelDimIdx) {
        int n = imgPlus.numDimensions() - (channelDimIdx >= 0 ? 1 : 0);
        CalibratedAxis[] axes = new CalibratedAxis[n];
        int i = 0;
        for (int d = 0; d < imgPlus.numDimensions(); d++) {
            if (d == channelDimIdx) continue;
            axes[i++] = imgPlus.axis(d).copy();
        }
        return axes;
    }

    public ImgPlus<UnsignedShortType> process() throws IOException {
//        // get the status Service
//        StatusService statusService = context.getService(StatusService.class);
//        //
//        // Get DatasetService and UIService from context
//        DatasetIOService ioService = context.getService(DatasetIOService.class);
//        // load the image
//        Dataset img = ioService.open(filePath.toString());
//        // open file with file path, pre-condition: the input image is 16-bit
//        ImgPlus<?> genericImgPlus = img.getImgPlus();
//        // Verify the type
//        if (!(genericImgPlus.firstElement() instanceof UnsignedShortType)) {
//            throw new IllegalArgumentException("Expected ShortType(16-bit) image");
//        }
//
//        ImgPlus<UnsignedShortType> imgPlus = (ImgPlus<UnsignedShortType>) genericImgPlus;
        // check if the image has channels
        int channelDimIdx = imgPlus.dimensionIndex(Axes.CHANNEL);
        boolean hasChannels = (channelDimIdx >= 0);
        long numChannels = hasChannels ? imgPlus.dimension(channelDimIdx) : 1;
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
        // get the spatial dimension size
        long width = imgPlus.dimension(xDim);
        long height = imgPlus.dimension(yDim);
        long depth = imgPlus.dimension(zDim);
        // ratio for each channel
        double weightCelluloseRatio = (double) weightCellulose /100;
        double weightLigninRatio = (double) weightLignin /100;
        // split the channels
        String baseName = imgPlus.getName();
        ArrayImgFactory<UnsignedShortType> factory = new ArrayImgFactory<>(new UnsignedShortType());
        Img<UnsignedShortType> celluloseImg = ImgView.wrap(Views.hyperSlice(imgPlus, channelDimIdx, 0), factory);
        Img<UnsignedShortType> ligninImg = ImgView.wrap(Views.hyperSlice(imgPlus, channelDimIdx, 1), factory);
        this.cellulose = new ImgPlus<>(celluloseImg, baseName + "_cellulose", axesWithoutChannel(channelDimIdx));
        this.lignin = new ImgPlus<>(ligninImg, baseName + "_lignin", axesWithoutChannel(channelDimIdx));
//        RandomAccessibleInterval<FloatType> cellulose32 = ops.convert().float32(Views.hyperSlice(imgPlus, channelDimIdx, 0));
//        RandomAccessibleInterval<FloatType> lignin32 = ops.convert().float32(Views.hyperSlice(imgPlus, channelDimIdx, 1));
//        RandomAccessibleInterval<FloatType> hybrid = ops.convert().float32(Views.hyperSlice(imgPlus, channelDimIdx, 1));
        Img<UnsignedShortType> hybrid = ops.create().img(ligninImg); // store the result for hybrid
//        // Containers for result
////        RandomAccessibleInterval<FloatType> celluloseMultiplied = ops.create().img(cellulose);
//        RandomAccessibleInterval<FloatType> ligninMultiplied = ops.create().img(lignin);
        Img<UnsignedShortType> projectedStack = ops.create().img(ligninImg);
        Img<UnsignedShortType> smoothedStack = ops.create().img(ligninImg);
//        // multiply with weight
//        ops.math().multiply(hybrid, cellulose, weightCelluloseRatioFloatType);
//        ops.math().multiply(ligninMultiplied, lignin, weightLigninRatioFloatType);
//        ops.math().add(hybrid,celluloseMultiplied,ligninMultiplied);
        LoopBuilder.setImages(celluloseImg,ligninImg,hybrid)
                .multiThreaded()
                .forEachPixel((c, l, h)->
                        h.setReal(c.get() * weightCelluloseRatio + l.get()*weightLigninRatio));
        hybridNonSmoothedStack = new ImgPlus<>(hybrid, baseName + "_hybrid", axesWithoutChannel(channelDimIdx));
        // perform window sliding Projection, each new slide is the average projection of all the slide in the window
        WindowSlidingProjection wsp = new WindowSlidingProjection();
        PropertyChangeListener slideProgressListener = new PropertyChangeListener() {
            @Override
            public void propertyChange(PropertyChangeEvent evt) {
                if ("currentSlice".equals(evt.getPropertyName())) {
                    int currentSliceProcess = (int) evt.getNewValue();
                    int progressValue = (int) Math.ceil((100.0 / depth) * currentSliceProcess);
                    setNewCurrentProgress(progressValue);
                }
            }
        };
        wsp.addPropertyChangeListener(slideProgressListener);
        wsp.averageProjection(hybrid,projectedStack,windowSize,(int)depth,(int)width,(int)height);
//        wsp.removePropertyChangeListener(slideProgressListener);
//        ImageJFunctions.show(projectedStack, "Projected Stack");
        // smooth the image using gaussian filter
        ops.filter().gauss(smoothedStack,projectedStack,sigmaValueForGaussianFilter);
        // assign to instance variable
        this.smoothedStackWidth = (int) width;
        this.smoothedStackHeight = (int) height;
        this.smoothedStackSlicesNumber = (int) depth;
//        cellulose = null; lignin = null; celluloseMultiplied = null; ligninMultiplied = null;
        hybridSmoothedStack = new ImgPlus<>(smoothedStack, baseName + "_hybrid_smoothed", axesWithoutChannel(channelDimIdx));
        return hybridSmoothedStack;
    }
}
