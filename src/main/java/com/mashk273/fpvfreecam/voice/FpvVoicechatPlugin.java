package com.mashk273.fpvfreecam.voice;
import com.mashk273.fpvfreecam.FpvFreecamClient;
import com.mashk273.fpvfreecam.config.FpvConfig;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import java.util.concurrent.ThreadLocalRandom;
public class FpvVoicechatPlugin implements VoicechatPlugin {
private short lastSample = 0;
private int holdCounter = 0;
@Override
public String getPluginId() { return "fpvfreecam"; }
@Override
public void initialize(VoicechatApi api) {}
@Override
public void registerEvents(EventRegistration registration) {
registration.registerEvent(ClientReceiveSoundEvent.class, this::onClientReceiveSound);
}
private void onClientReceiveSound(ClientReceiveSoundEvent event) {
if (!FpvFreecamClient.isFreecamActive()) return;
if (!FpvConfig.INSTANCE.enableRadioAudioFilter) return;
short[] audio = event.getRawAudio();
if (audio == null || audio.length == 0) return;
float degradation = FpvFreecamClient.getSignalDegradation();
if (degradation <= 0.03f) return;
ThreadLocalRandom rnd = ThreadLocalRandom.current();
boolean packetDrop = degradation > 0.72f && rnd.nextFloat() < (degradation - 0.68f) * 1.9f;
int downsampleStep = 1 + (int) (degradation * 6.0f);
float noiseAmp = degradation * degradation * 5500.0f;
float voiceGain = Math.max(0.15f, 1.0f - degradation * 0.65f);
for (int i = 0; i < audio.length; i++) {
if (packetDrop) {
audio[i] = (short) ((rnd.nextFloat() * 2f - 1f) * noiseAmp * 0.85f);
continue;
}
if (holdCounter <= 0) {
lastSample = audio[i];
holdCounter = downsampleStep;
}
holdCounter--;
float sample = Math.max(-18000f, Math.min(18000f, lastSample * voiceGain * (1.0f + degradation * 0.85f)));
float staticNoise = (rnd.nextFloat() * 2f - 1f) * noiseAmp;
int mixed = Math.round(sample + staticNoise);
audio[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, mixed));
}
event.setRawAudio(audio);
}
}
