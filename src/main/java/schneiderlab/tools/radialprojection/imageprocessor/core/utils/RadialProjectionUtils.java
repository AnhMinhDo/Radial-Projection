package schneiderlab.tools.radialprojection.imageprocessor.core.utils;

import ij.IJ;
import ij.ImagePlus;
import ij.measure.Calibration;
import net.imagej.ImgPlus;
import net.imglib2.RandomAccessibleInterval;
import net.imglib2.img.Img;
import net.imglib2.img.array.ArrayImgs;
import net.imglib2.img.display.imagej.ImageJFunctions;
import net.imglib2.type.numeric.integer.UnsignedShortType;
import net.imglib2.type.numeric.real.FloatType;
import net.imglib2.util.Intervals;
import net.imglib2.view.Views;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

public class RadialProjectionUtils {

    public static List<Point> deepCopyPoints(List<Point> points) {
        List<Point> copy = new ArrayList<>(points.size());
        for (Point p : points) {
            copy.add(new Point(p.x, p.y));
        }
        return copy;
    }

    public static ImagePlus copyAndConvertRandomAccessIntervalToImagePlus(RandomAccessibleInterval<UnsignedShortType> input, String name){
        // Create copy using cursors
        Img<UnsignedShortType> copy = ArrayImgs.unsignedShorts(Intervals.dimensionsAsLongArray(input));
        net.imglib2.Cursor<UnsignedShortType> srcCursor = Views.flatIterable(input).cursor();
        net.imglib2.Cursor<UnsignedShortType> dstCursor = copy.cursor();
        while (srcCursor.hasNext()) {
            dstCursor.next().set(srcCursor.next());
        }
        // Convert to ImagePlus
        ImagePlus impUnsignedShort = ImageJFunctions.wrapUnsignedShort(copy, name);
        impUnsignedShort.resetDisplayRange();
        return impUnsignedShort;
    }

    /**
     * Same as the RAI version, but carries the pixel size and unit of the ImgPlus over
     * to the ImagePlus Calibration. Dimensions are mapped by position, matching how
     * ImageJFunctions lays out the ImagePlus: d0 -> pixelWidth, d1 -> pixelHeight, d2 -> pixelDepth.
     */
    public static ImagePlus copyAndConvertRandomAccessIntervalToImagePlus(ImgPlus<UnsignedShortType> input, String name){
        ImagePlus imp = copyAndConvertRandomAccessIntervalToImagePlus(
                (RandomAccessibleInterval<UnsignedShortType>) input, name);
        if (input.numDimensions() == 3) {
            imp.setDimensions(1, (int) input.dimension(2), 1); // make the 3rd dimension Z slices
        }
        Calibration cal = imp.getCalibration();
        cal.pixelWidth = input.averageScale(0);
        if (input.numDimensions() > 1) cal.pixelHeight = input.averageScale(1);
        if (input.numDimensions() > 2) cal.pixelDepth = input.averageScale(2);
        String unit = input.axis(0).unit();
        if (unit != null && !unit.isEmpty()) cal.setUnit(unit);
        return imp;
    }

    public static String filenameWithoutExtension(String filenameWithExtension){
        int idx = filenameWithExtension.lastIndexOf(".");
        return filenameWithExtension.substring(0,idx);
    }

    /**
     * Pixel width from the ImagePlus calibration, in micrometers.
     * Falls back to the given value if the image is uncalibrated or the unit is not recognised.
     */
    public static double pixelSizeInMicron(ImagePlus imp, double fallbackInMicron) {
        Calibration cal = imp.getCalibration();
        double factor = unitToMicron(cal.getUnit());
        if (!cal.scaled() || Double.isNaN(factor)) {
            IJ.log("No usable calibration on " + imp.getTitle() + ", using pixel size from settings: " + fallbackInMicron + " µm");
            return fallbackInMicron;
        }
        if (Math.abs(cal.pixelWidth - cal.pixelHeight) > 1e-9) {
            IJ.log("Warning: pixelWidth (" + cal.pixelWidth + ") != pixelHeight (" + cal.pixelHeight + ") on " + imp.getTitle() + ", using pixelWidth");
        }
        return cal.pixelWidth * factor;
    }

    /** Conversion factor from the given length unit to micrometers, or NaN if the unit is not recognised. */
    public static double unitToMicron(String unit) {
        if (unit == null) return Double.NaN;
        switch (unit.trim().toLowerCase()) {
            case "µm": case "μm": case "um": case "micron": case "microns": case "micrometer": case "micrometers":
                return 1.0;
            case "nm": case "nanometer": case "nanometers":
                return 0.001;
            case "mm": case "millimeter": case "millimeters":
                return 1000.0;
            default:
                return Double.NaN;
        }
    }

    /**
     * Calibration for radial projection / unrolling outputs:
     * output X (one column per slice) = input Z, output Y = input Y.
     */
    public static Calibration projectionOutputCalibration(Calibration input) {
        Calibration out = new Calibration();
        out.pixelWidth = input.pixelDepth;
        out.pixelHeight = input.pixelHeight;
        out.setXUnit(input.getZUnit());
        out.setYUnit(input.getYUnit());
        return out;
    }
}
