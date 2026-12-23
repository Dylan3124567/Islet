package dylan.islet.world;

import dylan.islet.Islet;
import dylan.islet.Skyblock;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantFloat;

//Mix sustained note sequences onto one sample clock per channel. Isolated effects stay immediate.
public final class NoteMusic extends AbstractSoundInstance implements AudioStream {
    private static final int RATE = 24000, BEAT = RATE / 20;
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
    private static final Map<Identifier, CompletableFuture<Sample>> samples = new HashMap<>();
    private static final Map<SoundSource, Sequence> sequences = new EnumMap<>(SoundSource.class);
    private final float[] mix = new float[RATE * 5];
    private final Rhythm rhythm = new Rhythm();
    private int head, end;
    private volatile boolean closed;
    private static int seen, mixed, late;
    private static SoundSource channel;

    private static class Sequence {
        long first, last;
        int count;
        float pitch;
        boolean varied;
        NoteMusic stream;
    }

    private record Sample(float[] data, float rate) {}

    public interface Arrival { long islet$arrival(); }

    private NoteMusic(Identifier id, SoundSource source) {
        super(id, source, RandomSource.create());
        relative = true;
        attenuation = Attenuation.NONE;
    }

    public static void reset() {
        for (Sequence seq : sequences.values()) {
            if (seq.stream != null) Minecraft.getInstance().getSoundManager().stop(seq.stream);
        }
        sequences.clear();
        samples.clear();
    }

    public static String stats() {
        return "channel=" + channel + " notes=" + seen + " mixed=" + mixed + " late=" + late;
    }

    public static boolean observed() { return seen > 0; }

    public static boolean note(ClientboundSoundPacket packet) {
        if (!Skyblock.on() || !Pads.settings.smoothMusic) return false;
        Identifier id = packet.getSound().value().location();
        if (!id.getNamespace().equals("minecraft") || !id.getPath().startsWith("block.note_block.")) return false;
        seen++;
        channel = packet.getSource();
        Minecraft mc = Minecraft.getInstance();
        boolean records = channel == SoundSource.RECORDS || channel == SoundSource.MUSIC;
        if (!records && channel != SoundSource.MASTER && channel != SoundSource.BLOCKS) return false;
        if (mc.player == null || mc.player.distanceToSqr(packet.getX(), packet.getY(), packet.getZ()) > 36) return false;
        SoundManager manager = mc.getSoundManager();
        WeighedSoundEvents event = manager.getSoundEvent(id);
        if (event == null || event.getWeight() == 0) return false;
        var random = RandomSource.create(packet.getSeed());
        Sound sound = event.getSound(random);
        Identifier path = sound.getPath();
        if (samples.size() >= 48 && !samples.containsKey(path)) return false;
        Sample sample = samples.computeIfAbsent(path, key -> {
            Resource file = mc.getResourceManager().getResource(key).orElse(null);
            return file == null ? CompletableFuture.completedFuture(null)
                : CompletableFuture.supplyAsync(() -> decode(file));
        }).getNow(null);

        long now = packet instanceof Arrival arrival ? arrival.islet$arrival() : System.nanoTime();
        Sequence seq = sequences.computeIfAbsent(channel, key -> new Sequence());
        if (seq.count == 0 || now - seq.last > 1_500_000_000L) {
            seq.first = now;
            seq.count = 0;
            seq.pitch = packet.getPitch();
            seq.varied = false;
        }
        seq.last = now;
        seq.varied |= seq.pitch != packet.getPitch();
        seq.count++;
        if (sample == null || !seq.varied || seq.count < (records ? 4 : 9)
                || now - seq.first < (records ? 200_000_000L : 700_000_000L)) return false;
        float pitch = Math.clamp(packet.getPitch() * sound.getPitch().sample(random), 0.5f, 2f);
        float volume = Math.clamp(packet.getVolume() * sound.getVolume().sample(random), 0f, 1f);
        if (!Float.isFinite(pitch) || !(volume > 0)) return false;
        if (seq.stream == null || seq.stream.closed || !manager.isActive(seq.stream)) {
            seq.stream = new NoteMusic(id, channel);
            seq.stream.add(sample, pitch, volume, now);
            if (manager.play(seq.stream) == SoundEngine.PlayResult.NOT_STARTED) {
                seq.stream = null;
                return false;
            }
        } else if (!seq.stream.add(sample, pitch, volume, now)) return false;
        mixed++;
        return true;
    }

    private static Sample decode(Resource file) {
        try (var in = file.open(); var stream = new JOrbisAudioStream(in)) {
            var format = stream.getFormat();
            int channels = format.getChannels();
            if (channels < 1 || channels > 2 || format.getSampleRate() > 96000) return null;
            FloatArrayList data = new FloatArrayList();
            while (stream.readChunk(data::add)) {
                if (data.size() > 2 * channels * format.getSampleRate()) return null;
            }
            float[] mono = new float[data.size() / channels];
            for (int i = 0; i < mono.length; i++)
                mono[i] = channels == 1 ? data.getFloat(i) : (data.getFloat(i * 2) + data.getFloat(i * 2 + 1)) * .5f;
            return mono.length < 2 ? null : new Sample(mono, format.getSampleRate());
        } catch (IOException | RuntimeException e) {
            Islet.LOG.warn("Could not decode a note, using normal playback", e);
            return null;
        }
    }

    // Follow the phrase's pulse, not the jitter on each packet. Simultaneous notes share one sample.
    static final class Rhythm {
        private long start = Long.MIN_VALUE, last;
        private double pulse, time;
        private int repeats;

        int frame(long arrival) {
            if (start == Long.MIN_VALUE) start = last = arrival;
            double gap = (arrival - last) / 1e6;
            if (gap >= 24) {
                double elapsed = (arrival - start) / 1e6;
                double error = elapsed - time;
                if (pulse > 0 && gap < 500 && Math.abs(gap - pulse) <= Math.min(45, pulse * .42)) {
                    pulse += (gap - pulse) / Math.min(8, ++repeats);
                } else {
                    pulse = gap;
                    repeats = 1;
                }
                double period = Math.rint(pulse / 50) * 50;
                if (repeats >= 3 && Math.abs(period - pulse) > 10) period = pulse;
                double next = repeats >= 2 && Math.abs(error - period) <= 40 ? period : Math.round(error / 50) * 50;
                // Correct phase slowly. Real rests and changes of tempo retain their duration.
                time += Math.max(25, next + Math.clamp((error - next) * .12, -3, 3));
                last = arrival;
            }
            return 5 * BEAT + (int) Math.round(time * RATE / 1000);
        }
    }

    private synchronized boolean add(Sample sample, float pitch, float volume, long now) {
        int frame = rhythm.frame(now);
        if (closed || frame > head + RATE / 2 || head > 1_000_000_000) return false;
        if (frame < head) {
            frame = head;
            late++;
        }
        double step = sample.rate * pitch / RATE;
        for (double x = 0; x < sample.data.length - 1 && frame < head + mix.length; x += step) {
            int i = (int) x;
            mix[frame++ % mix.length] += volume * (float) (sample.data[i] + (sample.data[i + 1] - sample.data[i]) * (x - i));
        }
        end = Math.max(end, frame);
        return true;
    }

    @Override public synchronized ByteBuffer read(int bytes) {
        if (closed || head > end + 2 * RATE) {
            closed = true;
            return null;
        }
        int n = Math.min(bytes / 2, RATE / 25);
        ByteBuffer out = ByteBuffer.allocateDirect(n * 2).order(ByteOrder.nativeOrder());
        for (int i = 0; i < n; i++) {
            int slot = head++ % mix.length;
            float value = mix[slot], peak = Math.abs(value);
            if (peak > .8f) value = Math.copySign(1f - .2f / (1f + 5 * (peak - .8f)), value);
            out.putShort((short) (32767 * value));
            mix[slot] = 0;
        }
        return out.flip();
    }

    @Override public AudioFormat getFormat() { return FORMAT; }
    @Override public void close() { closed = true; }
    @Override public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary library, Identifier path, boolean loop) {
        return CompletableFuture.completedFuture(this);
    }

    @Override public WeighedSoundEvents getOrResolve(SoundManager manager) {
        var event = super.getOrResolve(manager);
        if (event != null) sound = new Sound(sound.getLocation(), ConstantFloat.of(1), ConstantFloat.of(1),
            1, sound.getType(), true, false, sound.getAttenuationDistance());
        return event;
    }
}
