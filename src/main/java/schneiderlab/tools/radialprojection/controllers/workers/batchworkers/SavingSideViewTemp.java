package schneiderlab.tools.radialprojection.controllers.workers.batchworkers;

import ij.IJ;
import ij.ImagePlus;
import ij.ImageStack;
import ij.io.FileSaver;
import ij.measure.Calibration;
import net.imagej.ImgPlus;
import net.imagej.axis.Axes;
import net.imagej.axis.AxisType;
import net.imagej.axis.DefaultLinearAxis;
import net.imglib2.Cursor;
import net.imglib2.RandomAccessibleInterval;
import net.imglib2.img.Img;
import net.imglib2.img.array.ArrayImgFactory;
import net.imglib2.img.display.imagej.ImageJFunctions;
import net.imglib2.type.numeric.integer.UnsignedShortType;
import net.imglib2.type.numeric.real.FloatType;
import net.imglib2.view.Views;
import org.scijava.Context;
import schneiderlab.tools.radialprojection.imageprocessor.core.ImageData;

import java.nio.file.Path;

public class SavingSideViewTemp {
    private ImageData<UnsignedShortType, UnsignedShortType> imageData;
    private Context context;

    public SavingSideViewTemp(ImageData<UnsignedShortType, UnsignedShortType> imageData, Context context) {
        this.imageData = imageData;
        this.context = context;
    }

    public  void execute () throws Exception {
        this.doInBackground();
    }

    protected Void doInBackground() throws Exception {
        RandomAccessibleInterval<UnsignedShortType> hybridStackNonSmoothed = imageData.getHybridStackNonSmoothed();
        RandomAccessibleInterval<UnsignedShortType> ligninStackNonSmoothed = imageData.getLignin();
        RandomAccessibleInterval<UnsignedShortType> celluloseStackNonSmoothed = imageData.getCellulose();
        ImgPlus<UnsignedShortType> hybrideStackSmoothed = imageData.getHybridStackSmoothed();
        int width = imageData.getHybridStackSmoothedWidth();
        int height = imageData.getHybridStackSmoothedHeight();
        int slices = imageData.getHybridStackSmoothedSlicesNumber();
        double scaleX = (double) ((int) imageData.getXyPixelSize()) / 1000;
        double scaleY = (double) ((int) imageData.getXyPixelSize()) / 1000;
        double scaleZ = (double) ((int) imageData.getzPixelSize()) / 1000;
        String unit = "microns";
        // prefer the calibration of the smoothed hybrid stack, the settings values above are the fallback
        String stackUnit = hybrideStackSmoothed.axis(0).unit();
        if (stackUnit != null && !stackUnit.isEmpty() && hybrideStackSmoothed.numDimensions() > 2) {
            scaleX = hybrideStackSmoothed.averageScale(0);
            scaleY = hybrideStackSmoothed.averageScale(1);
            scaleZ = hybrideStackSmoothed.averageScale(2);
            unit = stackUnit;
        } else {
            IJ.log("No calibration on the smoothed hybrid stack, using pixel size from settings for the side view temp file");
        }
        // build the path for the output
//            Path outputDir = imageData.getImageOutputPath();
//            String outputFileNameXylemWaterView = "Xylem_Water_View-"+filename;
        Path completeOutPutPath = imageData.getSideViewTempPathWithoutEdgeCentroid();
        IJ.log("temp image output path: " + completeOutPutPath);
        int noOfChannels = 4;
        ImgPlus<UnsignedShortType> merge = createEmptyImgPlusForMultipleChannels(
                width, scaleX,
                height, scaleY,
                noOfChannels,
                slices, scaleZ,
                1,
                unit);
        copyImgPlusToChannel(ligninStackNonSmoothed, merge, 0);
        copyImgPlusToChannel(celluloseStackNonSmoothed, merge, 1);
        copyImgPlusToChannel(hybridStackNonSmoothed, merge, 2);
        copyImgPlusToChannel(hybrideStackSmoothed, merge, 3);
//            copyByteProcessorToChannel(edgeAndCentroidMaskStack, merge,3);
        ImagePlus mergeImagePlus = ImageJFunctions.wrapUnsignedShort(merge, merge.getName());
        // set the calibration explicitly so FileSaver writes it into the TIFF header
        Calibration mergeCalibration = mergeImagePlus.getCalibration();
        mergeCalibration.pixelWidth = scaleX;
        mergeCalibration.pixelHeight = scaleY;
        mergeCalibration.pixelDepth = scaleZ;
        mergeCalibration.setUnit(unit);
        FileSaver mergeImagePlusSaver = new FileSaver(mergeImagePlus);
        mergeImagePlusSaver.saveAsTiff(completeOutPutPath.toAbsolutePath().toString());
        IJ.log("Saving ImagePlus SideView Complete: " + imageData.getImagePath().getFileName());
        // save the same result into the temp dir

        return null;
    }

    private static ImgPlus<UnsignedShortType>
    createEmptyImgPlusForMultipleChannels (long x,
                                           double scaleX,
                                           long y,
                                           double scaleY,
                                           long noOfChannels,
                                           long z,
                                           double scaleZ,
                                           long noOftimePoints,
                                           String unit
    ){
        // Assign axis types
        AxisType[] axisTypes = new AxisType[] {
                Axes.X, Axes.Y,  Axes.CHANNEL, Axes.Z,Axes.TIME
        };
        long[] dims = new long[] {x, y, noOfChannels, z, noOftimePoints};
        Img<UnsignedShortType> img = new ArrayImgFactory<>(new UnsignedShortType()).create(dims);
        ImgPlus<UnsignedShortType> imgPlus = new ImgPlus<>(img);
        // the default order of dimension in imagej2 is: X, Y, CHANNELS, Z , TIME; This corresponds to index 0,1,2,3,4
        imgPlus.setAxis(new DefaultLinearAxis(Axes.X,unit,scaleX),0);
        imgPlus.setAxis(new DefaultLinearAxis(Axes.Y,unit,scaleY),1);
        imgPlus.setAxis(new DefaultLinearAxis(Axes.Z,unit,scaleZ),3);
        imgPlus.setAxis(new DefaultLinearAxis(Axes.CHANNEL,"",1),2);
        imgPlus.setAxis(new DefaultLinearAxis(Axes.TIME,"",1),4);
//        for (int i = 0; i < axisTypes.length; i++) {
//            imgPlus.setAxis(new DefaultLinearAxis(axisTypes[i]), i);
//        }
        return imgPlus;
    }

    public static void copyImgPlusToChannel(RandomAccessibleInterval<UnsignedShortType> source, ImgPlus<UnsignedShortType> imgPlus, int channelPosition) {
        int channelDim = imgPlus.dimensionIndex(Axes.CHANNEL);
        // Get a view of just the desired channel
        RandomAccessibleInterval<UnsignedShortType> desiredChannel =
                Views.hyperSlice(imgPlus, channelDim, channelPosition);
        // Calculate min/max from source
//        double[] minMax = getMinMax(source);
        // Use cursors for efficient iteration
        Cursor<UnsignedShortType> srcCursor = Views.flatIterable(source).cursor();
        Cursor<UnsignedShortType> destCursor = Views.flatIterable(desiredChannel).cursor();
        // loop and copy data
        while (srcCursor.hasNext()) {
            destCursor.next().set(srcCursor.next());
        }
        // Update display range for channel
//        imgPlus.setChannelMinimum(channelPosition, minMax[0]);
//        imgPlus.setChannelMaximum(channelPosition, minMax[1]);
    }

    public static void copyByteProcessorToChannel(ImageStack source, ImgPlus<UnsignedShortType> imgPlus, int channelPosition) {
        int totalNumberOfPixelsInStack = source.getWidth()*source.getHeight()*source.getSize();
        int totalNumberOfPixelsInSlice = source.getWidth()*source.getHeight();
        byte[] bytes = new byte[totalNumberOfPixelsInStack];
        for (int z = 1; z < source.size()+1; z++) {
            byte[] bytes1 = (byte[]) source.getProcessor(z).getPixels();
            for (int i = 0; i < bytes1.length; i++) {
                bytes[totalNumberOfPixelsInSlice*(z-1)+i]=bytes1[i];
            }
        }
        int channelDim = imgPlus.dimensionIndex(Axes.CHANNEL);
        // Get a view of just the desired channel
        RandomAccessibleInterval<UnsignedShortType> desiredChannel =
                Views.hyperSlice(imgPlus, channelDim, channelPosition);
        // Use cursors for efficient iteration
        Cursor<UnsignedShortType> destCursor = Views.flatIterable(desiredChannel).cursor();
        // loop and copy data
        int index = 0;
        while (destCursor.hasNext()) {
            destCursor.next().set(byteToUnsignedShort(bytes[index]));
            index ++;
        }
        // Update display range for channel
        imgPlus.setChannelMinimum(channelPosition, 0);
        imgPlus.setChannelMaximum(channelPosition, 65535);
    }




    // Helper method to get min/max values
    private static double[] getMinMax(RandomAccessibleInterval<FloatType> image) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;

        for (FloatType pixel : Views.flatIterable(image)) {
            float val = pixel.get();
            min = Math.min(min, val);
            max = Math.max(max, val);
        }

        return new double[]{min, max};
    }

    // convert float value to unsignedShortType
    private static UnsignedShortType FloatTypeToUnsignedShort(FloatType floatTypeValue, double min, double max) {
        float value = floatTypeValue.get();
        // scale value to 0–65535
        double scaled = (value - min) / (max - min) * 65535;
        // clamp to 0–65535
        scaled = Math.max(0, Math.min(65535, scaled));
        UnsignedShortType ushort = new UnsignedShortType();
        ushort.set((int) Math.round(scaled));
        return ushort;
    }

    private static UnsignedShortType byteToUnsignedShort(byte byteValue){
        int unsignedValue = byteValue & 0xFF;
        // scale value to 0–65535
        double scaled = (double) (unsignedValue) / (255) * 65535;
        // clamp to 0–65535
        scaled = Math.max(0, Math.min(65535, scaled));
        UnsignedShortType ushort = new UnsignedShortType();
        ushort.set((int) Math.round(scaled));
        return ushort;
    }
}
