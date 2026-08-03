package schneiderlab.tools.radialprojection.imageprocessor.core.createsideview;

public enum StartAt {
    TOP("Top"),
    LEFT("Left"),
    BOTTOM("Bottom"),
    RIGHT("Right");

    private final String name;

    StartAt(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    @Override
    public String toString(){
        return getName();
    }
}
