package app.secretmode.keyboard.core;

/**
 * Whether Secret Mode is on. Switched on by hand, it stays on in every field until switched off
 * by hand. In an automatic field, switching applies to that field only.
 */
public final class SecretState {
    private boolean manual;
    private boolean auto;
    private Boolean override;

    public void onNewField(boolean autoField) {
        auto = autoField;
        override = null;
    }

    /** The app was added to or removed from the always-on list while its field is open. */
    public void setAuto(boolean autoField) {
        onNewField(autoField);
    }

    public boolean isOn() {
        return override != null ? override : manual || auto;
    }

    public void toggle() {
        boolean next = !isOn();
        if (auto) override = next;
        else manual = next;
    }
}
