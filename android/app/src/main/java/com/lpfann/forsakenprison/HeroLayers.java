package com.lpfann.forsakenprison;

/**
 * Zeichenreihenfolge des Helden samt Rüstungsebenen. Die Ebenen stammen aus
 * {@code tools/gen_hero_armor.py} und liegen deckungsgleich auf dem Grundsheet.
 */
final class HeroLayers {

    enum Layer {
        BASE(null), SHOES("shoes"), BODY("body"), GLOVES("gloves"),
        HELMET("helmet"), SHIELD("shield");

        /** Dateiname in assets/hero/, {@code null} für das Grundbild. */
        final String file;

        Layer(String file) {
            this.file = file;
        }
    }

    /** Blick nach oben: der Schild liegt hinter dem Körper. */
    private static final Layer[] BACK = {
            Layer.SHIELD, Layer.BASE, Layer.SHOES, Layer.BODY, Layer.GLOVES, Layer.HELMET};
    private static final Layer[] FRONT = {
            Layer.BASE, Layer.SHOES, Layer.BODY, Layer.GLOVES, Layer.HELMET, Layer.SHIELD};

    private HeroLayers() {
    }

    /** @param dir Zeile im Sheet, siehe {@link LightMaskKey#dirIndex}. Nicht verändern. */
    static Layer[] drawOrder(int dir) {
        return dir == 0 ? BACK : FRONT;
    }

    static boolean visible(Layer layer, boolean helmet, boolean body, boolean gloves,
                           boolean shield, boolean shoes) {
        switch (layer) {
            case HELMET:
                return helmet;
            case BODY:
                return body;
            case GLOVES:
                return gloves;
            case SHIELD:
                return shield;
            case SHOES:
                return shoes;
            default:
                return true;
        }
    }
}
