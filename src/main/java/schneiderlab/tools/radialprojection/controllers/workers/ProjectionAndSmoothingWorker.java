package schneiderlab.tools.radialprojection.controllers.workers;

import net.imagej.ImgPlus;
import net.imglib2.type.numeric.integer.UnsignedShortType;
import org.scijava.Context;
import schneiderlab.tools.radialprojection.imageprocessor.core.segmentation.CreateHybridStack;

import javax.swing.*;
import java.beans.PropertyChangeListener;

public class ProjectionAndSmoothingWorker extends SwingWorker<ImgPlus<UnsignedShortType>, Void> {
    private final ImgPlus<UnsignedShortType> sideView;
    private final int ligninToCelluloseWeight;
    private final int windowSizeinMicroMeter;
    private int windowSizeinSlideNumber;
    private final double sigmaValueFilter;
    private double radius;
    private final  Context context;
    private ImgPlus<UnsignedShortType> hybridStackNonSmoothed;
    private ImgPlus<UnsignedShortType> hybridStackSmoothed;
    private ImgPlus<UnsignedShortType> lignin;
    private ImgPlus<UnsignedShortType> cellulose;
    private int width;
    private int height;
    private int slicesNumber;

    public ProjectionAndSmoothingWorker(ImgPlus<UnsignedShortType> sideView,
                                        int ligninToCelluloseWeight,
                                        int windowSizeinMicroMeter,
                                        double sigmaValueFilter,
                                        double radius,
                                        Context context) {
        this.sideView = sideView;
        this.ligninToCelluloseWeight = ligninToCelluloseWeight;
        this.windowSizeinMicroMeter = windowSizeinMicroMeter;
        this.sigmaValueFilter = sigmaValueFilter;
        this.radius = radius;
        this.context = context;
    }

    public ImgPlus<UnsignedShortType> getHybridStackNonSmoothed() {
        return hybridStackNonSmoothed;
    }

    public ImgPlus<UnsignedShortType> getHybridStackSmoothed() {
        return hybridStackSmoothed;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getSlicesNumber() { return slicesNumber; }

    public ImgPlus<UnsignedShortType> getLignin() {return lignin;}

    public ImgPlus<UnsignedShortType> getCellulose() {return cellulose;}

    @Override
    protected ImgPlus<UnsignedShortType> doInBackground() throws Exception {
        windowSizeinSlideNumber = Math.round(windowSizeinMicroMeter/0.2f); //TODO: replace 0.2 f with a user-defined number
        CreateHybridStack chs = new CreateHybridStack(context,
                sideView,
                ligninToCelluloseWeight,
                windowSizeinSlideNumber,
                sigmaValueFilter,
                radius);
        PropertyChangeListener listener = evt -> {
            if ("progress".equals(evt.getPropertyName())) {
                setProgress((int) evt.getNewValue());
            }
        };
        chs.addPropertyChangeListener(listener);
        hybridStackSmoothed = chs.process();
//        chs.removePropertyChangeListener(listener);
        hybridStackNonSmoothed = chs.getHybridNonSmoothedStack();
        this.radius = chs.getRadius();
        this.width = chs.getSmoothedStackWidth();
        this.height = chs.getSmoothedStackHeight();
        this.slicesNumber = chs.getSmoothedStackSlicesNumber();
        this.cellulose = chs.getCellulose();
        this.lignin = chs.getLignin();
        return hybridStackSmoothed;
    }
}
