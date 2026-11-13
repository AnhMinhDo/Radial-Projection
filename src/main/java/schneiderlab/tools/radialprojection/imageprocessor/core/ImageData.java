package schneiderlab.tools.radialprojection.imageprocessor.core;

import ij.ImagePlus;
import ij.gui.Overlay;
import net.imagej.ImgPlus;
import net.imglib2.RandomAccessibleInterval;
import net.imglib2.type.numeric.NumericType;
import net.imglib2.type.numeric.real.FloatType;

import java.awt.*;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class ImageData<T extends NumericType<T>,
                        K extends NumericType<K>> {
    // pixel type in principle is non-negative Integer, 8-bit 0-255, 16-bit 0 65535
    // However, during image processing, calculations are performed and results with decimal number are unavoidable
    // Type T is for the sideView Pixel type, for viewing and saving image, type T can be UnsignedInteger
    // Type K is for calculation only but should be converted to type T after, type K should be FloatType
    private String imageName;
    private Path imagePath; // Path to image file
    private Path imageOutputPath; // Path to output dir of Segmentation and Radial Projection
    private Path outputDirPath; // Path to the Directory of output file
    private Path tempDirPath; // directory to store all the temporary files
    private Path serializedObjectPath; // path to the serialized ImageData object
    private Path sideViewPathWithoutEdgeCentroid;
    private Path sideViewTempPathWithoutEdgeCentroid;
    private Path hybridFirstSlicePath;
    // parameters
    private int numberOfChannels;
    private int originalWidth;
    private int originalHeight;
    private int originalNumberOfSlice;
    // parameters
    private double xyPixelSize;
    private double zPixelSize;
    private String unit="microns";
    private int analysisWindow;
    private double smoothingSigma;
    private int sliceIndexForTuning;
    private double innerVesselRadius;
    private int CelluloseToLigninRatio;
    // user select centroids
    private List<Point> userSelectedCentroidsList = new ArrayList<>();
    // output from the vessel Segmentation step
    // output-create side view
    private ImgPlus<T> sideView;// Side view
    private RandomAccessibleInterval<K> lignin;
//    private Path sideViewLigninPath;
    private RandomAccessibleInterval<K> cellulose;
//    private Path sideViewCellulosePath;
    private RandomAccessibleInterval<K> hybridStackNonSmoothed;
//    private Path sideViewHybridPath;
    private ImagePlus ligninImagePlus;
    private ImagePlus celluloseImagePlus;
    private ImagePlus hybridStackNonSmoothedImagePlus;
    private ImagePlus hybridStackSmoothedImagePlus;
    // output-projection and smoothing
    private RandomAccessibleInterval<K> hybridStackSmoothed;
//    private Path sideViewHybridSmoothedPath;
    private ImgPlus<K> projectedAndSmoothedHybrid;// projected and smooth hybrid
    private int hybridStackSmoothedWidth;
    private int hybridStackSmoothedHeight;
    private int hybridStackSmoothedSlicesNumber;
    // only 1 slice for user to select the centroid
    ImagePlus hybridFirstSlice;
    // output-process whole stack
    private ImagePlus RawSegmentation;
    private ImagePlus edgeBinaryMaskImagePlus;
    private ImagePlus EdgeCentroidMaskImagePlus;
    private Overlay overlaySegmentation;
    private ImagePlus impInByte;
    private HashMap<Integer, List<Point>> centroidHashMap;
    private List<Vessel> vesselList = new ArrayList<>() ; // Vessel objects
    private List<Path> vesselSerFilePathList = new ArrayList<>();
    // analysis input parameters
    private int noOfRandomLineScan;
    private double lengthOfLineScan;
    private int noOfRandomBox;
    private int RandomBoxWidth;

    public String getImageName() { return imageName; }

    public void setImageName(String imageName) { this.imageName = imageName; }

    public Path getImagePath() {
        return imagePath;
    }

    public void setImagePath(Path imagePath) {
        this.imagePath = imagePath;
    }

    public Path getImageOutputPath() {
        return imageOutputPath;
    }

    public void setImageOutputPath(Path imageOutputPath) {
        this.imageOutputPath = imageOutputPath;
    }

    public Path getOutputDirPath() {
        return outputDirPath;
    }


    public void setOutputDirPath(Path outputDirPath) { this.outputDirPath = outputDirPath; }

    public Path getTempDirPath() { return tempDirPath; }

    public void setTempDirPath(Path tempDirPath) { this.tempDirPath = tempDirPath; }

    public Path getSerializedObjectPath() {
        return serializedObjectPath;
    }

    public void setSerializedObjectPath(Path serializedObjectPath) {
        this.serializedObjectPath = serializedObjectPath;
    }

    public Path getSideViewPathWithoutEdgeCentroid() {
        return sideViewPathWithoutEdgeCentroid;
    }

    public void setSideViewPathWithoutEdgeCentroid(Path sideViewWithoutEdgeCentroid) {
        this.sideViewPathWithoutEdgeCentroid = sideViewWithoutEdgeCentroid;
    }

    public Path getSideViewTempPathWithoutEdgeCentroid() {
        return sideViewTempPathWithoutEdgeCentroid;
    }

    public void setSideViewTempPathWithoutEdgeCentroid(Path sideViewTempPathWithoutEdgeCentroid) {
        this.sideViewTempPathWithoutEdgeCentroid = sideViewTempPathWithoutEdgeCentroid;
    }

    public Path getHybridFirstSlicePath() {
        return hybridFirstSlicePath;
    }

    public void setHybridFirstSlicePath(Path hybridFirstSlicePath) {
        this.hybridFirstSlicePath = hybridFirstSlicePath;
    }

    public void setUserSelectedCentroidsList(List<Point> userSelectedCentroidsList) {
        this.userSelectedCentroidsList = userSelectedCentroidsList;
    }

    public int getNumberOfChannels() {
        return numberOfChannels;
    }

    public void setNumberOfChannels(int numberOfChannels) {
        this.numberOfChannels = numberOfChannels;
    }

    public int getOriginalWidth() {
        return originalWidth;
    }

    public void setOriginalWidth(int originalWidth) {
        this.originalWidth = originalWidth;
    }

    public int getOriginalHeight() {
        return originalHeight;
    }

    public void setOriginalHeight(int originalHeight) {
        this.originalHeight = originalHeight;
    }

    public int getOriginalNumberOfSlice() {
        return originalNumberOfSlice;
    }

    public void setOriginalNumberOfSlice(int originalNumberOfSlice) { this.originalNumberOfSlice = originalNumberOfSlice; }


    public double getXyPixelSize() {
        return xyPixelSize;
    }

    public void setXyPixelSize(double xyPixelSize) {
        this.xyPixelSize = xyPixelSize;
    }

    public double getzPixelSize() {
        return zPixelSize;
    }

    public void setzPixelSize(double zPixelSize) {
        this.zPixelSize = zPixelSize;
    }

    public String getUnit() { return unit;}

    public void setUnit(String unit) {this.unit = unit;}

    public int getAnalysisWindow() {
        return analysisWindow;
    }

    public void setAnalysisWindow(int analysisWindow) {
        this.analysisWindow = analysisWindow;
    }

    public double getSmoothingSigma() {
        return smoothingSigma;
    }

    public void setSmoothingSigma(double smoothingSigma) {
        this.smoothingSigma = smoothingSigma;
    }

    public int getSliceIndexForTuning() {
        return sliceIndexForTuning;
    }

    public void setSliceIndexForTuning(int sliceIndexForTuning) {
        this.sliceIndexForTuning = sliceIndexForTuning;
    }

    public double getInnerVesselRadius() {
        return innerVesselRadius;
    }

    public void setInnerVesselRadius(double innerVesselRadius) {
        this.innerVesselRadius = innerVesselRadius;
    }

    public int getCelluloseToLigninRatio() {
        return CelluloseToLigninRatio;
    }

    public void setCelluloseToLigninRatio(int celluloseToLigninRatio) {
        CelluloseToLigninRatio = celluloseToLigninRatio;
    }

    public List<Point> getUserSelectedCentroidsList() {
        return userSelectedCentroidsList;
    }

    public ImgPlus<T> getSideView() {
        return sideView;
    }

    public void setSideView(ImgPlus<T> sideView) {
        this.sideView = sideView;
    }

    public RandomAccessibleInterval<K> getLignin() {
        return lignin;
    }

    public void setLignin(RandomAccessibleInterval<K> lignin) {
        this.lignin = lignin;
    }

//    public Path getSideViewLigninPath() {
//        return sideViewLigninPath;
//    }
//
//    public void setSideViewLigninPath(Path sideViewLigninPath) {
//        this.sideViewLigninPath = sideViewLigninPath;
//    }

    public RandomAccessibleInterval<K> getCellulose() {
        return cellulose;
    }

    public void setCellulose(RandomAccessibleInterval<K> cellulose) {this.cellulose = cellulose;}

//    public Path getSideViewCellulosePath() {
//        return sideViewCellulosePath;
//    }
//
//    public void setSideViewCellulosePath(Path sideViewCellulosePath) {
//        this.sideViewCellulosePath = sideViewCellulosePath;
//    }

    public RandomAccessibleInterval<K> getHybridStackNonSmoothed() {
        return hybridStackNonSmoothed;
    }

    public void setHybridStackNonSmoothed(RandomAccessibleInterval<K> hybridStackNonSmoothed) {
        this.hybridStackNonSmoothed = hybridStackNonSmoothed;
    }

    public ImagePlus getHybridFirstSlice() {
        return hybridFirstSlice;
    }

    public void setHybridFirstSlice(ImagePlus hybridFirstSlice) {
        this.hybridFirstSlice = hybridFirstSlice;
    }

    //    public Path getSideViewHybridPath() {
//        return sideViewHybridPath;
//    }
//
//    public void setSideViewHybridPath(Path sideViewHybridPath) {
//        this.sideViewHybridPath = sideViewHybridPath;
//    }

    public ImagePlus getLigninImagePlus() {
        return ligninImagePlus;
    }

    public void setLigninImagePlus(ImagePlus ligninImagePlus) {
        this.ligninImagePlus = ligninImagePlus;
    }

    public ImagePlus getCelluloseImagePlus() {
        return celluloseImagePlus;
    }

    public void setCelluloseImagePlus(ImagePlus celluloseImagePlus) {
        this.celluloseImagePlus = celluloseImagePlus;
    }

    public ImagePlus getHybridStackNonSmoothedImagePlus() {
        return hybridStackNonSmoothedImagePlus;
    }

    public void setHybridStackNonSmoothedImagePlus(ImagePlus hybridStackNonSmoothedImagePlus) {
        this.hybridStackNonSmoothedImagePlus = hybridStackNonSmoothedImagePlus;
    }

    public RandomAccessibleInterval<K> getHybridStackSmoothed() {
        return hybridStackSmoothed;
    }

    public void setHybridStackSmoothed(RandomAccessibleInterval<K> hybridStackSmoothed) {
        this.hybridStackSmoothed = hybridStackSmoothed;
    }

//    public Path getSideViewHybridSmoothedPath() {
//        return sideViewHybridSmoothedPath;
//    }
//
//    public void setSideViewHybridSmoothedPath(Path sideViewHybridSmoothedPath) {
//        this.sideViewHybridSmoothedPath = sideViewHybridSmoothedPath;
//    }

    public ImagePlus getHybridStackSmoothedImagePlus() {
        return hybridStackSmoothedImagePlus;
    }

    public void setHybridStackSmoothedImagePlus(ImagePlus hybridStackSmoothedImagePlus) {
        this.hybridStackSmoothedImagePlus = hybridStackSmoothedImagePlus;
    }



    public ImgPlus<K> getProjectedAndSmoothedHybrid() {
        return projectedAndSmoothedHybrid;
    }

    public void setProjectedAndSmoothedHybrid(ImgPlus<K> projectedAndSmoothedHybrid) {
        this.projectedAndSmoothedHybrid = projectedAndSmoothedHybrid;
    }

    public int getHybridStackSmoothedWidth() {
        return hybridStackSmoothedWidth;
    }

    public void setHybridStackSmoothedWidth(int hybridStackSmoothedWidth) {
        this.hybridStackSmoothedWidth = hybridStackSmoothedWidth;
    }

    public int getHybridStackSmoothedHeight() {
        return hybridStackSmoothedHeight;
    }

    public void setHybridStackSmoothedHeight(int hybridStackSmoothedHeight) {
        this.hybridStackSmoothedHeight = hybridStackSmoothedHeight;
    }

    public int getHybridStackSmoothedSlicesNumber() {
        return hybridStackSmoothedSlicesNumber;
    }

    public void setHybridStackSmoothedSlicesNumber(int hybridStackSmoothedSlicesNumber) {
        this.hybridStackSmoothedSlicesNumber = hybridStackSmoothedSlicesNumber;
    }

    public ImagePlus getRawSegmentation() {
        return RawSegmentation;
    }

    public void setRawSegmentation(ImagePlus rawSegmentation) {
        RawSegmentation = rawSegmentation;
    }

    public ImagePlus getEdgeBinaryMaskImagePlus() {
        return edgeBinaryMaskImagePlus;
    }

    public void setEdgeBinaryMaskImagePlus(ImagePlus edgeBinaryMaskImagePlus) {
        this.edgeBinaryMaskImagePlus = edgeBinaryMaskImagePlus;
    }

    public ImagePlus getEdgeCentroidMaskImagePlus() {
        return EdgeCentroidMaskImagePlus;
    }

    public void setEdgeCentroidMaskImagePlus(ImagePlus edgeCentroidMaskImagePlus) {
        EdgeCentroidMaskImagePlus = edgeCentroidMaskImagePlus;
    }

    public Overlay getOverlaySegmentation() {
        return overlaySegmentation;
    }

    public void setOverlaySegmentation(Overlay overlaySegmentation) {
        this.overlaySegmentation = overlaySegmentation;
    }

    public ImagePlus getImpInByte() {
        return impInByte;
    }

    public void setImpInByte(ImagePlus impInByte) {
        this.impInByte = impInByte;
    }

    public HashMap<Integer, List<Point>> getCentroidHashMap() {
        return centroidHashMap;
    }

    public void setCentroidHashMap(HashMap<Integer, List<Point>> centroidHashMap) {
        this.centroidHashMap = centroidHashMap;
    }

    public List<Vessel> getVesselList() {
        return vesselList;
    }

    public void setVesselList(List<Vessel> vesselList) {
        this.vesselList = vesselList;
    }

    public void addToVesselList(Vessel vessel){
        this.vesselList.add(vessel);
    }

    public List<Path> getVesselSerFilePathList() {
        return vesselSerFilePathList;
    }

    public void setVesselSerFilePathList(List<Path> vesselSerFilePathList) {
        this.vesselSerFilePathList = vesselSerFilePathList;
    }

    public void addPathToVesselSerFilePathList(Path vesselSerFilePath){
        vesselSerFilePathList.add(vesselSerFilePath);
    }

    public int getNoOfRandomLineScan() {
        return noOfRandomLineScan;
    }

    public void setNoOfRandomLineScan(int noOfRandomLineScan) {
        this.noOfRandomLineScan = noOfRandomLineScan;
    }

    public double getLengthOfLineScan() {
        return lengthOfLineScan;
    }

    public void setLengthOfLineScan(double lengthOfLineScan) {
        this.lengthOfLineScan = lengthOfLineScan;
    }

    public int getNoOfRandomBox() {
        return noOfRandomBox;
    }

    public void setNoOfRandomBox(int noOfRandomBox) {
        this.noOfRandomBox = noOfRandomBox;
    }

    public int getRandomBoxWidth() {
        return RandomBoxWidth;
    }

    public void setRandomBoxWidth(int randomBoxWidth) {
        RandomBoxWidth = randomBoxWidth;
    }
}
