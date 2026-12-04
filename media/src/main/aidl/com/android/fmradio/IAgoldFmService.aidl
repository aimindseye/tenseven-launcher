// The remote binder of the stock Titan 2 FM Radio app (com.android.fmradio, FmService with IS_REMOTE=true).
// The declaration order fixes the transaction codes 1-7 and must not change.
package com.android.fmradio;

interface IAgoldFmService {
    void agEnableFmAudio(boolean enable);
    void agTuneStationAsync(float frequency);
    int agGetRssi();
    float agSeekStation(float frequency, boolean isUp);
    boolean agPowerUp(float frequency);
    void agPowerDownAsync();
    boolean agIsAntennaAvailable();
}
