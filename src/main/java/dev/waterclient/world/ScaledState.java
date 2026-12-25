package dev.waterclient.world;

/** Added to the item render state so the size survives until drawing. */
public interface ScaledState {
    float waterclient$scale();
    void waterclient$scale(float scale);
}
