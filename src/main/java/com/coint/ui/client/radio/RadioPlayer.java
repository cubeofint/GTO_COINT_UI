package com.coint.ui.client.radio;

import com.sedmelluq.discord.lavaplayer.container.adts.AdtsPacketHeader;
import com.sedmelluq.discord.lavaplayer.container.adts.AdtsStreamReader;
import com.sedmelluq.discord.lavaplayer.natives.aac.AacDecoder;
import com.sedmelluq.discord.lavaplayer.natives.mp3.Mp3Decoder;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * Client-side internet radio player.
 *
 * <p>Icecast ADTS AAC is parsed by LavaPlayer's ADTS reader and decoded by its native fdk-aac
 * wrapper (pure-Java JAAD produces silence on the Radio Record streams). Playback is decoupled
 * from the network: the network thread fills a 5-second ring buffer, a separate thread feeds
 * Java Sound with a 1-second prebuffer.</p>
 */
public final class RadioPlayer {
    public enum State { OFF, CONNECTING, PLAYING, ERROR }

    private static final Object LOCK = new Object();
    private static final Object AUDIO = new Object();
    private static final int CHUNK = 4096;
    private static final int MAX_PAYLOAD = 8192;

    private static volatile State state = State.OFF;
    private static volatile RadioStation station;
    private static volatile int volume = 10;
    private static volatile boolean stopping;
    private static volatile long stopAt;
    private static volatile float fadeFrom = 1F;
    private static volatile float fadeTarget = 1F;
    private static volatile long fadeStart;
    private static volatile long fadeMs = 1L;
    private static volatile String error = "";
    private static volatile boolean running;
    private static volatile long startedAt;
    private static volatile float level;
    private static final int SPECTRUM_BANDS = 32;
    private static final int FFT_SIZE = 1024;
    private static final float[] SPECTRUM = new float[SPECTRUM_BANDS];
    private static final float[] SPECTRUM_TARGET = new float[SPECTRUM_BANDS];
    private static long lastSpectrumTick;
    private static volatile boolean spectrumActive;
    private static final float[] FFT_RE = new float[FFT_SIZE];
    private static final float[] FFT_IM = new float[FFT_SIZE];
    private static final float[] FFT_WINDOW = new float[FFT_SIZE];

    static {
        for (int i = 0; i < FFT_SIZE; i++) {
            FFT_WINDOW[i] = (float) (0.5D - 0.5D * Math.cos(2D * Math.PI * i / (FFT_SIZE - 1)));
        }
    }
    private static volatile long generation;
    private static volatile long underruns;
    private static volatile String nowPlaying = "";

    private static Thread netThread;
    private static Thread outThread;

    private static volatile SourceDataLine line;
    private static volatile HttpURLConnection connection;

    private static byte[] ring = new byte[0];
    private static int ringSize;
    private static int ringRead;
    private static int ringWrite;
    private static int ringCount;
    private static volatile int sampleRate = 44100;
    private static volatile int channels = 2;
    private static boolean formatReady;

    private static byte[] scaled = new byte[0];
    private static int levelTick;

    private RadioPlayer() {
    }

    /* ------------------------------------------------------------------ api */

    public static State state() {
        return state;
    }

    public static boolean isOn() {
        return state != State.OFF;
    }

    public static RadioStation station() {
        return station == null ? RadioStations.first() : station;
    }

    public static String error() {
        return error;
    }

    public static long startedAt() {
        return startedAt;
    }

    /** Smoothed 0..1 loudness of the last played frame, for the equalizer animation. */
    public static float level() {
        return level;
    }

    /** Smoothed 0..1 magnitude of one log-spaced band, for the real audio visualizer. */
    public static float spectrum(int band) {
        int i = Math.max(0, Math.min(SPECTRUM_BANDS - 1, band));
        return SPECTRUM[i];
    }

    /**
     * Advances the displayed bars toward the latest FFT result. Safe to call from every render
     * pass: it only does work once per ~8 ms, so the visualizer runs at screen refresh rate
     * instead of stepping at the audio-chunk rate.
     */
    public static void tickSpectrum() {
        long now = System.currentTimeMillis();
        long delta = now - lastSpectrumTick;
        if (delta < 8L) return;
        lastSpectrumTick = now;
        float dt = Math.min(0.1F, delta / 1000F);
        for (int i = 0; i < SPECTRUM_BANDS; i++) {
            float target = SPECTRUM_TARGET[i];
            float current = SPECTRUM[i];
            float rate = target > current
                    ? 1F - (float) Math.exp(-dt * 34F)   // fast attack
                    : 1F - (float) Math.exp(-dt * 11F);  // gentle decay
            SPECTRUM[i] = current + (target - current) * rate;
        }
    }

    public static int spectrumBands() {
        return SPECTRUM_BANDS;
    }

    /** FFT only runs while the radio panel is open; the HUD logo uses a cheap fake animation. */
    public static void setSpectrumActive(boolean active) {
        spectrumActive = active;
        if (!active) {
            java.util.Arrays.fill(SPECTRUM, 0F);
            java.util.Arrays.fill(SPECTRUM_TARGET, 0F);
        }
    }

    /** Current track title from the stream's ICY metadata, empty when unknown. */
    public static String nowPlaying() {
        return nowPlaying;
    }

    public static int volume() {
        return volume;
    }

    public static void setVolume(int percent) {
        volume = Math.max(0, Math.min(100, percent));
    }

    public static void toggle() {
        if (isOn()) {
            stop();
        } else {
            play(station());
        }
    }

    public static void play(RadioStation next) {
        RadioStation target = next == null ? RadioStations.first() : next;
        synchronized (LOCK) {
            stopInternal();
            station = target;
            error = "";
            nowPlaying = "";
            state = State.CONNECTING;
            running = true;
            long gen = ++generation;
            resetAudio();

            Thread net = new Thread(() -> netLoop(target, gen), "COINT-Radio-Net");
            net.setDaemon(true);
            net.setPriority(Thread.NORM_PRIORITY);
            netThread = net;

            Thread out = new Thread(() -> outLoop(gen), "COINT-Radio-Out");
            out.setDaemon(true);
            out.setPriority(Math.min(Thread.MAX_PRIORITY, Thread.NORM_PRIORITY + 1));
            outThread = out;

            net.start();
            out.start();
        }
    }

    public static void stop() {
        synchronized (LOCK) {
            if (running && !stopping && state == State.PLAYING) {
                // Fade the last ~220 ms instead of cutting the stream dead. The output thread
                // drains the ring buffer, then closes the line on its own.
                state = State.OFF;
                error = "";
                level = 0F;
                stopping = true;
                stopAt = System.currentTimeMillis() + 220L;
                beginFade(currentFade(), 0F, 220L);
                synchronized (AUDIO) {
                    AUDIO.notifyAll();
                }
                return;
            }
            stopInternal();
            state = State.OFF;
            error = "";
        }
    }

    public static void next() {
        play(RadioStations.index(RadioStations.indexOf(station()) + 1));
    }

    public static void previous() {
        play(RadioStations.index(RadioStations.indexOf(station()) - 1));
    }

    public static void retry() {
        play(station());
    }

    /* ---------------------------------------------------------------- network */

    private static void netLoop(RadioStation current, long gen) {
        while (alive(gen)) {
            HttpURLConnection conn = null;
            try {
                state = State.CONNECTING;
                conn = (HttpURLConnection) new URL(current.url()).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(15000);
                conn.setRequestProperty("User-Agent", "COINT-Radio/1.0");
                conn.setRequestProperty("Accept", "*/*");
                conn.setRequestProperty("Connection", "close");
                conn.setRequestProperty("Icy-MetaData", "1");
                connection = conn;

                int code = conn.getResponseCode();
                if (code != 200) throw new IOException("HTTP " + code);

                int metaInt = parseMetaInt(conn.getHeaderField("icy-metaint"));
                InputStream raw = conn.getInputStream();
                InputStream audio = metaInt > 0 ? new IcyInputStream(raw, metaInt) : raw;
                try (InputStream in = new BufferedInputStream(audio, 128 * 1024)) {
                    String contentType = conn.getContentType();
                    if (contentType != null
                            && (contentType.contains("mpeg") || contentType.contains("mp3"))) {
                        decodeMp3(in, gen);
                    } else {
                        decodeAac(in, gen);
                    }
                }
            } catch (Throwable t) {
                if (!alive(gen)) break;
                state = State.ERROR;
                String message = shortMessage(t);
                if (!message.equals(error)) {
                    error = message;
                    com.coint.ui.CointUiMod.LOGGER.warn("[RADIO] {}: {}", current.id(), message);
                }
            } finally {
                HttpURLConnection c = conn;
                if (c != null) {
                    try {
                        c.disconnect();
                    } catch (Throwable ignored) {
                    }
                }
                if (connection == conn) connection = null;
            }

            if (!alive(gen)) break;
            sleep(1500);
        }
    }

    private static void decodeAac(InputStream in, long gen) throws Exception {
        AdtsStreamReader reader = new AdtsStreamReader(in);
        AacDecoder decoder = new AacDecoder();
        try {
            ByteBuffer direct = ByteBuffer.allocateDirect(MAX_PAYLOAD).order(ByteOrder.nativeOrder());
            ByteBuffer out = null;
            ShortBuffer samples = null;
            int frameSamples = 0;
            int streamRate = 44100;
            int streamChannels = 2;
            byte[] payload = new byte[MAX_PAYLOAD];
            byte[] pcm = new byte[0];
            AdtsPacketHeader previous = null;

            AdtsPacketHeader header;
            while (alive(gen) && (header = reader.findPacketHeader()) != null) {
                if (header.payloadLength <= 0 || header.payloadLength > payload.length) {
                    reader.nextPacket();
                    continue;
                }
                if (previous == null || !header.canUseSameDecoder(previous)) {
                    decoder.configure(header.profile, header.sampleRate, header.channels);
                    samples = null;
                    out = null;
                    frameSamples = 0;
                    streamRate = header.sampleRate;
                    streamChannels = header.channels;
                }

                int read = readFully(in, payload, header.payloadLength);
                if (read < header.payloadLength) break;

                direct.clear();
                direct.put(payload, 0, header.payloadLength);
                direct.flip();
                decoder.fill(direct);

                if (samples == null) {
                    AacDecoder.StreamInfo info = decoder.resolveStreamInfo();
                    if (info != null && info.frameSize > 0 && info.channels > 0) {
                        frameSamples = info.frameSize * info.channels;
                        streamRate = info.sampleRate;
                        streamChannels = info.channels;
                        out = ByteBuffer.allocateDirect(frameSamples * 2)
                                .order(ByteOrder.nativeOrder());
                        samples = out.asShortBuffer();
                    }
                }

                if (samples != null) {
                    samples.clear();
                    while (alive(gen) && decoder.decode(samples, false)) {
                        int bytes = frameSamples * 2;
                        if (pcm.length < bytes) pcm = new byte[bytes];
                        for (int i = 0; i < frameSamples; i++) {
                            int value = samples.get(i);
                            pcm[i * 2] = (byte) value;
                            pcm[i * 2 + 1] = (byte) (value >> 8);
                        }
                        push(pcm, bytes, streamRate, streamChannels, gen);
                        samples.clear();
                    }
                }

                reader.nextPacket();
                previous = header;
            }
        } finally {
            decoder.close();
        }
    }

    private static void decodeMp3(InputStream in, long gen) throws Exception {
        Mp3Decoder decoder = new Mp3Decoder();
        try {
            ByteBuffer input = ByteBuffer.allocateDirect(Mp3Decoder.getMaximumFrameSize())
                    .order(ByteOrder.nativeOrder());
            ShortBuffer output = ByteBuffer.allocateDirect(8192 * 2)
                    .order(ByteOrder.nativeOrder()).asShortBuffer();
            byte[] window = new byte[4];
            int windowLength = 0;
            byte[] pcm = new byte[0];

            while (alive(gen)) {
                int next = in.read();
                if (next < 0) break;
                if (windowLength < 4) {
                    window[windowLength++] = (byte) next;
                } else {
                    shift(window);
                    window[3] = (byte) next;
                }
                if (windowLength < 4) continue;

                if (!Mp3Decoder.hasFrameSync(window, 0) || !Mp3Decoder.isValidFrame(window, 0)) {
                    shift(window);
                    windowLength = 3;
                    continue;
                }

                int size = Mp3Decoder.getFrameSize(window, 0);
                if (size < 4 || size > Mp3Decoder.getMaximumFrameSize()) {
                    shift(window);
                    windowLength = 3;
                    continue;
                }

                byte[] frame = new byte[size];
                System.arraycopy(window, 0, frame, 0, 4);
                if (readFully(in, frame, 4, size - 4) < size - 4) break;

                int rate = Mp3Decoder.getFrameSampleRate(frame, 0);
                int channels = Mp3Decoder.getFrameChannelCount(frame, 0);
                int frameSamples = (int) Mp3Decoder.getSamplesPerFrame(frame, 0);
                if (rate <= 0 || channels <= 0 || frameSamples <= 0) {
                    windowLength = 0;
                    continue;
                }

                input.clear();
                input.put(frame, 0, size);
                input.flip();
                output.clear();
                output.limit(channels * frameSamples);
                decoder.decode(input, output);
                int produced = output.limit();
                int bytes = produced * 2;
                if (pcm.length < bytes) pcm = new byte[bytes];
                for (int i = 0; i < produced; i++) {
                    int value = output.get(i);
                    pcm[i * 2] = (byte) value;
                    pcm[i * 2 + 1] = (byte) (value >> 8);
                }
                push(pcm, bytes, rate, channels, gen);
                windowLength = 0;
            }
        } finally {
            decoder.close();
        }
    }

    private static void shift(byte[] window) {
        window[0] = window[1];
        window[1] = window[2];
        window[2] = window[3];
    }

    private static int readFully(InputStream in, byte[] target, int offset, int length)
            throws IOException {
        int done = 0;
        while (done < length) {
            int read = in.read(target, offset + done, length - done);
            if (read < 0) break;
            done += read;
        }
        return done;
    }

    private static int readFully(InputStream in, byte[] target, int length) throws IOException {
        return readFully(in, target, 0, length);
    }

    private static int parseMetaInt(String value) {
        try {
            return value == null ? 0 : Math.max(0, Integer.parseInt(value.trim()));
        } catch (Exception e) {
            return 0;
        }
    }

    private static String parseIcyTitle(byte[] data, int length) {
        if (length <= 0) return "";
        String text = new String(data, 0, length, StandardCharsets.UTF_8);
        if (text.indexOf('\uFFFD') >= 0) {
            try {
                text = new String(data, 0, length, Charset.forName("windows-1251"));
            } catch (Throwable ignored) {
            }
        }
        int start = text.indexOf("StreamTitle='");
        if (start < 0) return "";
        start += 13;
        int end = text.indexOf("';", start);
        if (end < 0) return "";
        String title = text.substring(start, end).trim();
        title = title.replaceAll("\\p{Cntrl}", "").trim();
        if (title.isEmpty()) return "";
        return title.length() > 120 ? title.substring(0, 120) : title;
    }

    /** Strips Icecast metadata blocks out of the audio stream and captures StreamTitle. */
    private static final class IcyInputStream extends FilterInputStream {
        private final int metaInt;
        private int remaining;

        private IcyInputStream(InputStream in, int metaInt) {
            super(in);
            this.metaInt = metaInt;
            this.remaining = metaInt;
        }

        @Override
        public int read() throws IOException {
            if (remaining == 0) readMetadata();
            int value = super.read();
            if (value >= 0) remaining--;
            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            if (length == 0) return 0;
            if (remaining == 0) readMetadata();
            int read = super.read(buffer, offset, Math.min(length, remaining));
            if (read > 0) remaining -= read;
            return read;
        }

        private void readMetadata() throws IOException {
            int lengthByte = super.read();
            if (lengthByte < 0) {
                remaining = metaInt;
                return;
            }
            int size = lengthByte * 16;
            if (size > 0) {
                byte[] data = new byte[size];
                int offset = 0;
                while (offset < size) {
                    int read = super.read(data, offset, size - offset);
                    if (read < 0) break;
                    offset += read;
                }
                String title = parseIcyTitle(data, offset);
                if (!title.isEmpty()) nowPlaying = title;
            }
            remaining = metaInt;
        }
    }

    /* --------------------------------------------------------------- playback */

    private static void outLoop(long gen) {
        boolean started = false;
        try {
            while (outAlive(gen)) {
                try {
                    byte[] chunk;
                    int n;
                    synchronized (AUDIO) {
                        if (!formatReady) {
                            AUDIO.wait(100);
                            continue;
                        }
                        int prebuffer = Math.max(CHUNK, sampleRate * channels * 2);
                        if (!started) {
                            if (ringCount < prebuffer) {
                                AUDIO.wait(100);
                                continue;
                            }
                            started = true;
                            beginFade(0F, 1F, 240L);
                        } else if (ringCount == 0) {
                            underruns++;
                            if (underruns % 20 == 1) {
                                com.coint.ui.CointUiMod.LOGGER.warn(
                                        "[RADIO] underrun #{} (rate={}, ch={})", underruns,
                                        sampleRate, channels);
                            }
                            AUDIO.wait(80);
                            continue;
                        }
                        n = Math.min(CHUNK, ringCount);
                        chunk = new byte[n];
                        copyOut(chunk, n);
                        AUDIO.notifyAll();
                    }

                    ensureLine(sampleRate, channels);
                    updateLevel(chunk, n);
                    writeScaled(chunk, n);
                    if (!stopping && state != State.PLAYING) {
                        state = State.PLAYING;
                        error = "";
                        startedAt = System.currentTimeMillis();
                        com.coint.ui.CointUiMod.LOGGER.info("[RADIO] playing {} ({} Hz, {} ch)",
                                station().id(), sampleRate, channels);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (Throwable t) {
                    if (!alive(gen)) return;
                    state = State.ERROR;
                    error = shortMessage(t);
                    sleepQuietly(500);
                }
            }
        } finally {
            if (stopping && generation == gen) finishFadeStop(gen);
        }
    }

    private static void beginFade(float from, float to, long ms) {
        fadeFrom = from;
        fadeTarget = to;
        fadeStart = System.currentTimeMillis();
        fadeMs = Math.max(1L, ms);
    }

    private static float currentFade() {
        long duration = Math.max(1L, fadeMs);
        float t = Math.min(1F, (System.currentTimeMillis() - fadeStart) / (float) duration);
        return fadeFrom + (fadeTarget - fadeFrom) * t;
    }

    /** The output thread outlives a stop request for the fade, the network thread does not. */
    private static boolean outAlive(long gen) {
        if (generation != gen) return false;
        if (!stopping) return running;
        return System.currentTimeMillis() < stopAt;
    }

    private static void finishFadeStop(long gen) {
        synchronized (LOCK) {
            if (generation != gen) return;
            stopping = false;
            running = false;
            state = State.OFF;
            nowPlaying = "";
            closeLine();
            HttpURLConnection c = connection;
            connection = null;
            if (c != null) {
                try {
                    c.disconnect();
                } catch (Throwable ignored) {
                }
            }
            Thread net = netThread;
            netThread = null;
            if (net != null) net.interrupt();
            outThread = null;
        }
    }

    /* ------------------------------------------------------------ ring buffer */

    private static void push(byte[] pcm, int length, int rate, int ch, long gen)
            throws InterruptedException {
        if (rate <= 0 || ch <= 0 || length <= 0) return;
        synchronized (AUDIO) {
            if (!formatReady || rate != sampleRate || ch != channels) {
                sampleRate = rate;
                channels = ch;
                ringSize = rate * ch * 2 * 5;
                ring = new byte[ringSize];
                ringRead = 0;
                ringWrite = 0;
                ringCount = 0;
                formatReady = true;
                state = State.CONNECTING;
                AUDIO.notifyAll();
            }
            int offset = 0;
            while (alive(gen) && offset < length) {
                while (alive(gen) && ringCount == ringSize) AUDIO.wait(200);
                if (!alive(gen)) return;
                int space = ringSize - ringCount;
                int part = Math.min(space, length - offset);
                int first = Math.min(part, ringSize - ringWrite);
                System.arraycopy(pcm, offset, ring, ringWrite, first);
                if (part > first) System.arraycopy(pcm, offset + first, ring, 0, part - first);
                ringWrite = (ringWrite + part) % ringSize;
                ringCount += part;
                offset += part;
                AUDIO.notifyAll();
            }
        }
    }

    private static void copyOut(byte[] dst, int n) {
        int first = Math.min(n, ringSize - ringRead);
        System.arraycopy(ring, ringRead, dst, 0, first);
        if (n > first) System.arraycopy(ring, 0, dst, first, n - first);
        ringRead = (ringRead + n) % ringSize;
        ringCount -= n;
    }

    private static void resetAudio() {
        synchronized (AUDIO) {
            ring = new byte[0];
            ringSize = 0;
            ringRead = 0;
            ringWrite = 0;
            ringCount = 0;
            formatReady = false;
            level = 0F;
            java.util.Arrays.fill(SPECTRUM, 0F);
            java.util.Arrays.fill(SPECTRUM_TARGET, 0F);
            AUDIO.notifyAll();
        }
    }

    /* ----------------------------------------------------------------- output */

    private static void ensureLine(int rate, int ch) throws Exception {
        SourceDataLine current = line;
        if (current != null
                && Math.round(current.getFormat().getSampleRate()) == rate
                && current.getFormat().getChannels() == ch) {
            return;
        }
        closeLine();
        AudioFormat format = new AudioFormat(rate, 16, ch, true, false);
        DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
        if (!AudioSystem.isLineSupported(info)) {
            throw new IOException("audio device does not support " + rate + " Hz / " + ch + " ch");
        }
        SourceDataLine opened = (SourceDataLine) AudioSystem.getLine(info);
        // 3 seconds in the OS buffer, plus our 5-second ring: survives GC and network jitter.
        opened.open(format, Math.max(rate * ch * 2 * 3, 1 << 15));
        opened.start();
        line = opened;
    }

    private static void writeScaled(byte[] pcm, int n) {
        SourceDataLine out = line;
        if (out == null) return;
        int v = volume;
        float gain = (v / 100F) * currentFade();
        if (gain >= 0.999F) {
            out.write(pcm, 0, n);
            return;
        }
        byte[] buf = scaled;
        if (buf.length < n) {
            buf = new byte[n];
            scaled = buf;
        }
        for (int i = 0; i < n; i += 2) {
            int sample = (short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8));
            int value = Math.round(sample * gain);
            if (value > 32767) value = 32767;
            if (value < -32768) value = -32768;
            buf[i] = (byte) value;
            buf[i + 1] = (byte) (value >> 8);
        }
        out.write(buf, 0, n);
    }

    private static void updateLevel(byte[] pcm, int n) {
        levelTick++;
        if ((levelTick & 3) == 0) {
            double sum = 0;
            int count = 0;
            for (int i = 0; i < n - 1; i += 64) {
                int sample = (short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8));
                sum += (double) sample * sample;
                count++;
            }
            if (count > 0) {
                float rms = (float) (Math.sqrt(sum / count) / 32768.0);
                level = Math.min(1F, level * 0.65F + rms * 1.6F * 0.35F);
            }
        }
        analyzeSpectrum(pcm, n);
    }

    /** Real FFT spectrum: 32 log-spaced bands from 40 Hz to 16 kHz. */
    private static void analyzeSpectrum(byte[] pcm, int n) {
        if (!spectrumActive) return;
        int ch = Math.max(1, channels);
        int frames = Math.min(FFT_SIZE, n / (2 * ch));
        if (frames <= 0) return;

        for (int i = 0; i < FFT_SIZE; i++) {
            float sample = 0F;
            if (i < frames) {
                int pos = i * ch * 2;
                int value = (short) ((pcm[pos] & 0xFF) | (pcm[pos + 1] << 8));
                sample = value / 32768F;
            }
            FFT_RE[i] = sample * FFT_WINDOW[i];
            FFT_IM[i] = 0F;
        }
        fft(FFT_RE, FFT_IM);

        double binHz = Math.max(1D, sampleRate / (double) FFT_SIZE);
        double low = 40D;
        double high = 16000D;
        double ratio = high / low;
        double reference = FFT_SIZE * 0.25D;

        for (int b = 0; b < SPECTRUM_BANDS; b++) {
            double f0 = low * Math.pow(ratio, b / (double) SPECTRUM_BANDS);
            double f1 = low * Math.pow(ratio, (b + 1) / (double) SPECTRUM_BANDS);
            int k0 = Math.max(1, (int) Math.floor(f0 / binHz));
            int k1 = Math.max(k0 + 1, (int) Math.ceil(f1 / binHz));
            k1 = Math.min(k1, FFT_SIZE / 2 - 1);

            double sum = 0D;
            for (int k = k0; k <= k1; k++) {
                double re = FFT_RE[k];
                double im = FFT_IM[k];
                sum += Math.sqrt(re * re + im * im);
            }
            double mag = sum / Math.max(1, k1 - k0 + 1);
            double dbfs = 20D * Math.log10(mag / reference + 1E-9D);
            float value = (float) ((dbfs + 60D) / 60D);
            value = Math.max(0F, Math.min(1F, value));
            value = (float) Math.pow(value, 1.25D);

            SPECTRUM_TARGET[b] = value;
        }
    }

    /** In-place iterative radix-2 FFT (no allocations). */
    private static void fft(float[] re, float[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                float tr = re[i];
                re[i] = re[j];
                re[j] = tr;
                float ti = im[i];
                im[i] = im[j];
                im[j] = ti;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double angle = -2D * Math.PI / len;
            float wLenR = (float) Math.cos(angle);
            float wLenI = (float) Math.sin(angle);
            for (int i = 0; i < n; i += len) {
                float wR = 1F;
                float wI = 0F;
                int half = len >> 1;
                for (int j = 0; j < half; j++) {
                    int a = i + j;
                    int b = a + half;
                    float uR = re[a];
                    float uI = im[a];
                    float vR = re[b] * wR - im[b] * wI;
                    float vI = re[b] * wI + im[b] * wR;
                    re[a] = uR + vR;
                    im[a] = uI + vI;
                    re[b] = uR - vR;
                    im[b] = uI - vI;
                    float nextR = wR * wLenR - wI * wLenI;
                    wI = wR * wLenI + wI * wLenR;
                    wR = nextR;
                }
            }
        }
    }

    /* ------------------------------------------------------------------ state */

    private static boolean alive(long gen) {
        return running && !stopping && generation == gen;
    }

    private static void stopInternal() {
        running = false;
        stopping = false;
        stopAt = 0L;
        fadeFrom = 1F;
        fadeTarget = 1F;
        fadeStart = 0L;
        fadeMs = 1L;
        nowPlaying = "";
        generation++;
        synchronized (AUDIO) {
            AUDIO.notifyAll();
        }
        closeLine();
        HttpURLConnection c = connection;
        connection = null;
        if (c != null) {
            try {
                c.disconnect();
            } catch (Throwable ignored) {
            }
        }
        Thread net = netThread;
        Thread out = outThread;
        netThread = null;
        outThread = null;
        if (net != null) net.interrupt();
        if (out != null) out.interrupt();
    }

    private static void closeLine() {
        SourceDataLine out = line;
        line = null;
        if (out != null) {
            try {
                out.stop();
                out.flush();
                out.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    private static String shortMessage(Throwable t) {
        String message = t.getMessage();
        if (message == null || message.isBlank()) message = t.getClass().getSimpleName();
        return message.length() > 80 ? message.substring(0, 80) : message;
    }
}
