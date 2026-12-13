package org.pots.potsmod.models.render;

public enum HudAlignment {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right");

    private final String label;

    HudAlignment(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public HudAlignment step(int delta) {
        HudAlignment[] values = values();
        int next = Math.floorMod(ordinal() + delta, values.length);
        return values[next];
    }
}
