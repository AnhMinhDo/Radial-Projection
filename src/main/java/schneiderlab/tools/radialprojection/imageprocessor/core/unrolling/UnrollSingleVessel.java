package schneiderlab.tools.radialprojection.imageprocessor.core.unrolling;

import ij.ImagePlus;
import ij.ImageStack;
import ij.gui.Line;
import ij.gui.ProfilePlot;
import ij.measure.Calibration;
import ij.process.ByteProcessor;
import ij.process.ImageProcessor;
import ij.process.ShortProcessor;

import java.awt.*;
import java.util.List;

public class UnrollSingleVessel {
    private final ImageStack rawImageStack;
    private final ImageStack hybridSmoothedStack;
    private final ImageStack binaryMaskEdgeImageStack;
    private final List<Point> centroidList;
    private final int angleStep;
    private final int angleCount;
    private final int maxRadius;
    private final int outputHeight;
    private final int outputWidth;
    private final double xyPixelSize;
    private final String unit;
    private ShortProcessor hybridWallProcessor;

    public UnrollSingleVessel(ImagePlus hybridSmoothedStack,
                            ImagePlus rawStack,
                           ImagePlus binaryMaskEdge,
                           List<Point> centroidList1Vessel,
                           int angleStep) {
        this.rawImageStack = rawStack.getImageStack();
        this.hybridSmoothedStack = hybridSmoothedStack.getImageStack();
        this.binaryMaskEdgeImageStack = binaryMaskEdge.getImageStack();
        this.angleStep = angleStep;
        this.angleCount = (int) Math.ceil(360.0 / angleStep); // 360 degree of a circle
        this.centroidList = centroidList1Vessel;
        this.outputHeight = (int)Math.ceil((double)Math.min(binaryMaskEdge.getHeight(), binaryMaskEdge.getWidth())*3.14); // the vessel must be enclosed inside the image of each slice, which means its diameter cannot be larger than the height(or width depend on which one is smaller) of that image, therefore, the circumference of the vessel cannot excess image_height*3.14
        this.outputWidth = rawImageStack.size();
        this.maxRadius = (int)Math.min(binaryMaskEdge.getHeight(),binaryMaskEdge.getWidth())/4;
        Calibration cal = rawStack.getCalibration();
        this.xyPixelSize = cal.pixelWidth;
        this.unit = cal.getUnit();
    }

    // process function here
    public ImagePlus process(){
        performUnrolling();
        ImagePlus result = new ImagePlus("Unrolled Vessel", hybridWallProcessor);
        Calibration cal = result.getCalibration();
        cal.setUnit(this.unit);
        cal.pixelWidth = this.xyPixelSize;
        cal.pixelHeight = this.xyPixelSize;
        return result;
    }

    private void performUnrolling(){
        // create 2D array to store intermediate result
        short[][] intermediateResult = new short[outputHeight][outputWidth];
        // perform main process
        for (int i = 1; i < binaryMaskEdgeImageStack.getSize()+1; i++) { // for each slice in the binary mask stack
            int cx = centroidList.get(i-1).x; // get the x value of centroid at slice i
            int cy = centroidList.get(i-1).y; // get the y value of centroid at slice i
            ByteProcessor binaryMaskWithBorderByteProcessor = (ByteProcessor) binaryMaskEdgeImageStack.getProcessor(i).duplicate();
            maskTheBorderOfBinaryImage(binaryMaskWithBorderByteProcessor);
            unrolling1Vessel1Slide(binaryMaskWithBorderByteProcessor,
                    cx,cy,
                    maxRadius,
                    intermediateResult,
                    i-1,
                    rawImageStack.getProcessor(i),
                    hybridSmoothedStack.getProcessor(i),
                    angleStep,
                    angleCount);
//            System.err.println("after unrolling1Vessel1Slide");
        }
        // find the last row with signal, anything below stores only zero value and should be discarded
        int lastRowWithSignalIndex = findLastRowContainingSignal(intermediateResult);
        // create output processor
        this.hybridWallProcessor = new ShortProcessor(outputWidth,lastRowWithSignalIndex+1);
        // write the intensity to the outputImageProcessor
        short[] resultShortProcessorArray = (short[])hybridWallProcessor.getPixels();
        for (int rowIdx = 0; rowIdx <= lastRowWithSignalIndex; rowIdx++) {
            for (int colIdx = 0; colIdx < outputWidth; colIdx++) {
                resultShortProcessorArray[rowIdx*outputWidth+colIdx] = intermediateResult[rowIdx][colIdx];
            }
        }

    }

    public void unrolling1Vessel1Slide(ImageProcessor binaryMask,
                                                   int cx, int cy,
                                                   int maxRadius,
                                                   short[][] output2DArray,
                                                   int currentSliceIdx,
                                                   ImageProcessor rawSliceProcessor,
                                                   ImageProcessor hybridSliceProcessor,
                                                   int angleStep,
                                                   int angleCount) {
        Point previousIntersection= new Point(cx,cy);
        int previousIntersectionIdx = 0;
        Point firstIntersection;
        for (int i = 0; i < angleCount; i ++) { // for each angle
            if(i == 0){ // for the first angle,
                double rad = Math.toRadians(0); // get the value in radian of the current angle, the first angle is 0 degree
                double x2 = cx + maxRadius * Math.cos(rad);
                double y2 = cy - maxRadius * Math.sin(rad);
                x2 = Math.max(0,Math.min(x2, binaryMask.getWidth()-1));
                y2 = Math.max(0,Math.min(y2, binaryMask.getHeight()-1));
                Line line = new Line(cx, cy, x2, y2);
                // Get profile (pixel values along line)
                ImagePlus binaryMaskWithROI = new ImagePlus("binary mask with ROI", binaryMask);
                binaryMaskWithROI.setRoi(line);
                ProfilePlot binaryMaskWithROIprofile = new ProfilePlot(binaryMaskWithROI);
                double[] profileBinaryMaskValues = binaryMaskWithROIprofile.getProfile();
                ImagePlus hybridSmoothedWithLineScan = new ImagePlus("Hybrid smoothed with line scan", hybridSliceProcessor);
                hybridSmoothedWithLineScan.setRoi(line);
                ProfilePlot hybridSmoothedWithLineScanProfile = new ProfilePlot(hybridSmoothedWithLineScan);
                double[] profileHybridSmoothedValues = hybridSmoothedWithLineScanProfile.getProfile();
                for (int j = 0; j < profileBinaryMaskValues.length; j++) { // traverse each of the pixel on the line
                    if(profileBinaryMaskValues[j] > 0){ // find the signal of the mask
                        Result result = selectBestSignal3(cx,cy,rad,j,profileHybridSmoothedValues,rawSliceProcessor);
                        output2DArray[0][currentSliceIdx] = result.getIntensityValueOnTheOriginalImage();
                        previousIntersection = new Point(result.getxCoordinate(), result.getyCoordinate());
                        firstIntersection = new Point(result.getxCoordinate(), result.getyCoordinate());
                        break;
                    }
                }
            } else {
                double rad = Math.toRadians(i*angleStep); // get the value in radian of the current angle
                double x2 = cx + maxRadius * Math.cos(rad);
                double y2 = cy - maxRadius * Math.sin(rad);
                x2 = Math.max(0,Math.min(x2, binaryMask.getWidth()-1));
                y2 = Math.max(0,Math.min(y2, binaryMask.getHeight()-1));
                Line line = new Line(cx, cy, x2, y2);
                // Get profile (pixel values along line)
                ImagePlus binaryMaskWithROI = new ImagePlus("binary mask with ROI", binaryMask);
                binaryMaskWithROI.setRoi(line);
                ProfilePlot binaryMaskWithROIprofile = new ProfilePlot(binaryMaskWithROI);
                double[] profileBinaryMaskValues = binaryMaskWithROIprofile.getProfile();
                ImagePlus hybridSmoothedWithLineScan = new ImagePlus("Hybrid smoothed with line scan", hybridSliceProcessor);
                hybridSmoothedWithLineScan.setRoi(line);
                ProfilePlot hybridSmoothedWithLineScanProfile = new ProfilePlot(hybridSmoothedWithLineScan);
                double[] profileHybridSmoothedValues = hybridSmoothedWithLineScanProfile.getProfile();
                for (int j = 0; j < profileBinaryMaskValues.length; j++) { // traverse each of the pixel on the line
                    if(profileBinaryMaskValues[j] > 0){ // find the signal of the mask
//                        System.err.println("found intersection");
                        // get the pixel intensity at the intersection
                        Result result = selectBestSignal3(cx,cy,rad,j,profileHybridSmoothedValues,rawSliceProcessor);
                        short pixelIntensityAtIntersection = result.getIntensityValueOnTheOriginalImage();
                        // calculate intersect point
                        Point intersectPoint = new Point(result.getxCoordinate(), result.getyCoordinate());
//                        System.err.println("Intersect point: " + intersectPoint);
                        // get the Line from previous point to current intersect point
                        Line connectLine = new Line(previousIntersection.getX(),
                                previousIntersection.getY(),
                                intersectPoint.getX(),
                                intersectPoint.getY());
//                        System.err.println("Draw line from previous point to current point");
                        Point[] allPointsArray =connectLine.getContainedPoints();
//                        System.err.println("get allPointsArray with length: " + allPointsArray.length);
                        for (int k = 1; k < allPointsArray.length; k++) { // start from 1 to skip the first point(this point intensity has been assigned to output from the previous loop)
                            Point checkedPoint = allPointsArray[k];
                            float intensity = rawSliceProcessor.getf(checkedPoint.x,checkedPoint.y);
                            output2DArray[previousIntersectionIdx+k][currentSliceIdx] = (short)intensity;
                        }
//                        System.err.println("complete for loop to assign points to the outputArray");
                        output2DArray[previousIntersectionIdx+allPointsArray.length][currentSliceIdx] = pixelIntensityAtIntersection;
                        previousIntersection = intersectPoint;
                        previousIntersectionIdx = previousIntersectionIdx + allPointsArray.length;
                        break;
                    }
                }
            }
        }
    }

    private static void maskTheBorderOfBinaryImage(ByteProcessor binaryImage){
        byte[] imagePixelArray = (byte[]) binaryImage.getPixels();
        int width = binaryImage.getWidth();
        int height = binaryImage.getHeight();
        for (int x = 0; x < width; x++) {
            imagePixelArray[x] = (byte)255;
            imagePixelArray[(width*(height-1)) + x] = (byte)255;
        }

        // mark the left edge and right edge
        for (int y = 0; y < height; y++) {
            imagePixelArray[y*width] = (byte)255; // left border
            imagePixelArray[y*width + (width-1)] = (byte)255; // right border
        }
    }

    private static short selectBestSignal (int cx, int cy, double rad, int currentIndex, ImageProcessor imageProcessor){
        //point at interception
        int px = (int)(cx + (currentIndex+1) * Math.cos(rad));
        int py = (int)(cy - (currentIndex+1) * Math.sin(rad));
        //point before interception
        int px_b = (int)(cx + (currentIndex) * Math.cos(rad));
        int py_b = (int)(cy - (currentIndex) * Math.sin(rad));
        //point after interception
        int px_a = (int)(cx + (currentIndex+2) * Math.cos(rad));
        int py_a = (int)(cy - (currentIndex+2) * Math.sin(rad));
        return (short)Math.max(imageProcessor.getf(px,py),
                Math.max(imageProcessor.getf(px_b,py_b),imageProcessor.getf(px_a,py_a))); // select the highest signal out of the 3 points to ensure the best projection quality
    }

    private Result selectBestSignal3(int cx, int cy, double rad, int currentIndex, double[] profileHybridSmoothedSlice, ImageProcessor rawSliceProcessor){
        double max = profileHybridSmoothedSlice[currentIndex-1];
        int idxMax = currentIndex-1;
        int range = currentIndex/2; // TODO: range value is still not optimal, should come up with better threshold
        for (int i = currentIndex; i <Math.min(currentIndex+range,profileHybridSmoothedSlice.length-currentIndex); i++) {
            if (profileHybridSmoothedSlice[i] > max){
                max = profileHybridSmoothedSlice[i];
                idxMax = i;
            }
        }
        int px = (int)(cx + idxMax * Math.cos(rad));
        int py = (int)(cy - idxMax * Math.sin(rad));
        return new Result(idxMax,(short) rawSliceProcessor.getf(px, py),px, py);
    }

    private static int findLastRowContainingSignal(short[][] array2D){
        int newRowCount = array2D.length; // initially, all rows are considered containing signal
        for (int i = array2D.length-1; i >= 0; i--) { // iterate each row from bottom to top
            boolean allZero = true;
            for (int j = 0; j < array2D[0].length; j++) { // iterate each column in row i
                if(array2D[i][j] != 0){ // found row with signal
                    allZero = false;
                    break; // stop the inner loop
                }
            }
            if(allZero){ // no signal is found for this row
                newRowCount--; // update the result variable, the row with signal must be above
            } else {
                break; // stop the loop when the row signal is found
            }
        }
        return newRowCount;
    }

    private class Result{
        private int indexOnTheProfile;
        private short intensityValueOnTheOriginalImage;
        private int xCoordinate;
        private int yCoordinate;

        public Result(int indexOnTheProfile, short intensityValueOnTheOriginalImage, int xCoordinate, int yCoordinate) {
            this.indexOnTheProfile = indexOnTheProfile;
            this.intensityValueOnTheOriginalImage = intensityValueOnTheOriginalImage;
            this.xCoordinate = xCoordinate;
            this.yCoordinate = yCoordinate;
        }

        public int getIndexOnTheProfile() {
            return indexOnTheProfile;
        }

        public short getIntensityValueOnTheOriginalImage() {
            return intensityValueOnTheOriginalImage;
        }

        public int getxCoordinate() {
            return xCoordinate;
        }

        public int getyCoordinate() {
            return yCoordinate;
        }
    }

}

