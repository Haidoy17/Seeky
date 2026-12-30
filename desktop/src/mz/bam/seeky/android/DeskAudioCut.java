package mz.bam.seeky.android;

import de.sciss.jump3r.mp3.*;
import de.sciss.jump3r.mpg.Common;
import de.sciss.jump3r.mpg.Interface;
import de.sciss.jump3r.mpg.MPGLib;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 5.103 · Corta uma música em pedaços pequenos para a transcrição. MP3, WAV e AIFF são abertos e gravados em MP3 mono
 * de 16 kHz (cerca de 0,24 MB por minuto, como no telemóvel); M4A e AAC saem tal como estão, sem perda, porque o Java
 * não os sabe abrir. Tudo em memória e um pedaço de cada vez.
 */
abstract class DeskAudioCut {
    static final int KBPS = 32;
    final File file;
    long durationMs;
    DeskAudioCut(File file) { this.file = file; }

    static final class Piece {
        final byte[] data; final String mime; final long startMs, durationMs;
        Piece(byte[] data, String mime, long startMs, long durationMs) { this.data = data; this.mime = mime; this.startMs = startMs; this.durationMs = durationMs; }
    }
    /** O som entre dois instantes, pronto a enviar. */
    abstract Piece piece(long fromMs, long toMs) throws IOException;
    /** Pedaços de {@code size} ms; um resto muito curto junta-se ao último. */
    int count(long size) { return (int) Math.max(1, (durationMs + size - size / 6) / size); }
    Piece piece(int i, long size) throws IOException { return piece(i * size, i == count(size) - 1 ? durationMs : (i + 1) * size); }

    static DeskAudioCut open(File f) throws IOException {
        DeskAudioCut a;
        switch (DeskLibrary.ext(f.getName())) {
            case "mp3": a = new Mp3(f); break;
            case "wav": a = new Pcm(f, false); break;
            case "aif": case "aiff": a = new Pcm(f, true); break;
            case "aac": a = new Adts(f); break;
            case "m4a": case "m4b": case "mp4": case "m4v": a = new Mp4(f); break;
            default: throw new IOException("O Seeky ainda não transcreve ficheiros ." + DeskLibrary.ext(f.getName()) + " no computador.");
        }
        if (a.durationMs < 500) throw new IOException("Este ficheiro não tem som para transcrever.");
        return a;
    }

    /** Recebe amostras de 16 bits e devolve MP3 mono de 16 kHz. */
    static final class Encoder {
        final ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 19);
        final Mp3Writer mp3 = new Mp3Writer(out, LyricsText.RATE, 1, KBPS);
        final LyricsText.Resampler down;
        short[] small = new short[0]; int[] wide = new int[0];
        Encoder(int rate, int channels) { down = new LyricsText.Resampler(rate, channels); }
        void add(short[] pcm, int frames) throws IOException {
            if (small.length < down.capacity(frames)) { small = new short[down.capacity(frames)]; wide = new int[small.length]; }
            int n = down.process(pcm, frames, small); for (int i = 0; i < n; i++) wide[i] = small[i] << 16;
            if (n > 0) mp3.write(wide, n);
        }
        byte[] finish() throws IOException { try { mp3.finish(); return out.toByteArray(); } finally { mp3.close(); } }
    }

    // ---------------------------------------------------------------- MP3
    static final class Mp3 extends DeskAudioCut {
        static final int[][] BITS = {{0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0}, {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0}};
        static final int[] RATES = {44100, 48000, 32000};
        /** Tramas antes do corte que só servem para o descodificador apanhar o fio. */
        static final int WARM = 12;
        long[] at = new long[1 << 14]; int frames, rate, channels, samples;

        Mp3(File f) throws IOException {
            super(f);
            try (RandomAccessFile in = new RandomAccessFile(f, "r")) {
                long end = in.length(), p = 0; byte[] b = new byte[1 << 16]; in.seek(0);
                byte[] id = new byte[10]; if (in.read(id) == 10 && id[0] == 'I' && id[1] == 'D' && id[2] == '3') p = 10 + DeskTags.syncsafe(id, 6) + ((id[5] & 0x10) != 0 ? 10 : 0);
                long base = -1; int have = 0; boolean locked = false;
                while (p + 4 <= end) {
                    if (base < 0 || p < base || p + 4 > base + have) { in.seek(p); base = p; have = 0; for (int n; have < b.length && (n = in.read(b, have, b.length - have)) > 0; ) have += n; if (have < 4) break; }
                    int h = DeskTags.int32(b, (int) (p - base)), size = size(h);
                    if (size <= 0 || rate > 0 && rate(h) != rate) { p++; locked = false; continue; }
                    if (!locked && p + size + 4 <= end) { // um cabeçalho verdadeiro tem outro logo a seguir
                        in.seek(p + size); byte[] next = new byte[4]; in.readFully(next); if (size(DeskTags.int32(next, 0)) <= 0 || rate(DeskTags.int32(next, 0)) != rate(h)) { p++; continue; }
                        locked = true;
                    }
                    if (rate == 0) { rate = rate(h); channels = (h >> 6 & 3) == 3 ? 1 : 2; samples = lsf(h) ? 576 : 1152; }
                    if (frames == at.length) at = Arrays.copyOf(at, frames * 2);
                    at[frames++] = p; p += size;
                }
                if (frames == at.length) at = Arrays.copyOf(at, frames + 1); at[frames] = Math.min(p, end);
            }
            if (rate > 0) durationMs = frames * (long) samples * 1000 / rate;
        }
        static boolean lsf(int h) { return (h >> 19 & 3) != 3; }
        static int rate(int h) { int v = h >> 19 & 3, r = h >> 10 & 3; return r == 3 ? 0 : RATES[r] >> (v == 3 ? 0 : v == 2 ? 1 : 2); }
        /** Tamanho da trama de camada III com este cabeçalho, ou 0 se não for um. */
        static int size(int h) {
            if ((h >>> 21) != 0x7ff || (h >> 19 & 3) == 1 || (h >> 17 & 3) != 1) return 0;
            int kbps = BITS[lsf(h) ? 1 : 0][h >> 12 & 15], r = rate(h); if (kbps == 0 || r == 0) return 0;
            return (lsf(h) ? 72000 : 144000) * kbps / r + (h >> 9 & 1);
        }
        @Override Piece piece(long fromMs, long toMs) throws IOException {
            int a = (int) Math.min(frames, fromMs * rate / 1000 / samples), z = (int) Math.min(frames, (toMs * rate / 1000 + samples - 1) / samples), first = Math.max(0, a - WARM);
            byte[] raw = new byte[(int) (at[z] - at[first])]; try (RandomAccessFile in = new RandomAccessFile(file, "r")) { in.seek(at[first]); in.readFully(raw); }
            long start = a * (long) samples * 1000 / rate, length = (z - a) * (long) samples * 1000 / rate;
            try {
                MPGLib lib = new MPGLib(); Interface face = new Interface(); Common common = new Common(); lib.setModules(face, common); face.setModules(new VBRTag(), common);
                MPGLib.mpstr_tag hip = lib.hip_decode_init(); short[] l = new short[1152 * 2], r = new short[1152 * 2], both = new short[1152 * 2]; MP3Data info = new MP3Data();
                Encoder enc = new Encoder(rate, channels); long made = 0;
                for (int i = first; i < z; i++) {
                    int from = (int) (at[i] - at[first]), size = (int) (at[i + 1] - at[i]); byte[] one = Arrays.copyOfRange(raw, from, from + size);
                    int n = lib.hip_decode1_headers(hip, one, size, l, r, info);
                    for (int guard = 0; n > 0 && guard < 8; guard++) {
                        made += n; if (i >= a) { if (channels == 1) enc.add(l, n); else { for (int k = 0; k < n; k++) { both[2 * k] = l[k]; both[2 * k + 1] = r[k]; } enc.add(both, n); } }
                        n = lib.hip_decode1_headers(hip, one, 0, l, r, info);
                    }
                }
                lib.hip_decode_exit(hip);
                if (made < (z - first) * (long) samples / 2) throw new IOException("mp3");
                return new Piece(enc.finish(), "audio/mp3", start, length);
            } catch (IOException | RuntimeException | AssertionError e) {
                // uma variante que o descodificador não conhece: as mesmas tramas, sem as comprimir
                return new Piece(Arrays.copyOfRange(raw, (int) (at[a] - at[first]), raw.length), "audio/mp3", start, length);
            }
        }
    }

    // ---------------------------------------------------------------- WAV e AIFF
    static final class Pcm extends DeskAudioCut {
        final Mp3Writer.Wav w; final boolean big;
        Pcm(File f, boolean aiff) throws IOException {
            super(f);
            try (RandomAccessFile in = new RandomAccessFile(f, "r")) { boolean[] order = {aiff}; w = aiff ? aiff(in, order) : Mp3Writer.wav(in); big = order[0]; }
            durationMs = w.dataBytes / (w.bits / 8 * w.channels) * 1000 / w.rate;
        }
        static Mp3Writer.Wav aiff(RandomAccessFile in, boolean[] big) throws IOException {
            Mp3Writer.Wav w = new Mp3Writer.Wav(); w.format = 1; long at = 12, end = in.length();
            while (at + 8 <= end) {
                in.seek(at); byte[] c = new byte[4]; in.readFully(c); String id = new String(c, StandardCharsets.US_ASCII); long size = in.readInt() & 0xffffffffL;
                if (id.equals("COMM")) {
                    w.channels = in.readUnsignedShort(); in.readInt(); w.bits = in.readUnsignedShort(); int exp = in.readUnsignedShort() & 0x7fff; long mant = in.readLong(); w.rate = (int) Math.round((mant >>> 1) * Math.pow(2, exp - 16383 - 62));
                    if (size >= 22) { in.readFully(c); String kind = new String(c, StandardCharsets.US_ASCII); if (kind.equals("sowt")) big[0] = false; else if (!kind.equals("NONE") && !kind.equals("twos")) throw new IOException("AIFF comprimido (" + kind.trim() + ") não suportado."); }
                } else if (id.equals("SSND")) { long skip = in.readInt() & 0xffffffffL; w.dataAt = at + 16 + skip; w.dataBytes = Math.min(size - 8 - skip, end - w.dataAt); }
                at += 8 + size + (size & 1);
            }
            if (w.dataAt == 0 || w.channels < 1 || w.rate <= 0 || w.bits < 8 || w.bits > 32 || w.bits % 8 != 0) throw new IOException("AIFF sem áudio.");
            return w;
        }
        @Override Piece piece(long fromMs, long toMs) throws IOException {
            int size = w.bits / 8, frame = size * w.channels, ch = Math.min(2, w.channels); long all = w.dataBytes / frame, a = Math.min(all, fromMs * w.rate / 1000), z = Math.min(all, toMs * w.rate / 1000);
            Encoder enc = new Encoder(w.rate, ch); byte[] buf = new byte[frame * 4096]; short[] pcm = new short[ch * 4096];
            try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
                in.seek(w.dataAt + a * frame);
                for (long left = z - a; left > 0; ) {
                    int n = (int) Math.min(4096, left); in.readFully(buf, 0, n * frame);
                    for (int i = 0; i < n; i++) for (int c = 0; c < ch; c++) { int at = i * frame + c * size; pcm[i * ch + c] = (short) (big ? (size == 1 ? buf[at] << 8 : buf[at] << 8 | buf[at + 1] & 255) : Mp3Writer.sample(buf, at, w) >> 16); }
                    enc.add(pcm, n); left -= n;
                }
            }
            return new Piece(enc.finish(), "audio/mp3", a * 1000 / w.rate, (z - a) * 1000 / w.rate);
        }
    }

    // ---------------------------------------------------------------- AAC
    static final class Adts extends DeskAudioCut {
        static final int[] RATES = {96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000, 7350};
        long[] at = new long[1 << 14]; int frames, rate;
        Adts(File f) throws IOException {
            super(f);
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(f), 1 << 16))) {
                long p = 0; byte[] h = new byte[7];
                in.mark(10); byte[] id = new byte[10]; in.readFully(id); if (id[0] == 'I' && id[1] == 'D' && id[2] == '3') { p = 10 + DeskTags.syncsafe(id, 6); in.skipNBytes(p - 10); } else in.reset();
                while (true) {
                    try { in.readFully(h); } catch (EOFException e) { break; }
                    int size = (h[3] & 3) << 11 | (h[4] & 255) << 3 | (h[5] & 255) >> 5, r = h[2] >> 2 & 15;
                    if ((h[0] & 255) != 0xff || (h[1] & 0xf0) != 0xf0 || size < 7 || r >= RATES.length) break;
                    if (rate == 0) rate = RATES[r]; if (frames == at.length) at = Arrays.copyOf(at, frames * 2);
                    at[frames++] = p; p += size; try { in.skipNBytes(size - 7); } catch (EOFException e) { frames--; p -= size; break; }
                }
                if (frames == at.length) at = Arrays.copyOf(at, frames + 1); at[frames] = p;
            }
            if (rate > 0) durationMs = frames * 1024L * 1000 / rate;
        }
        @Override Piece piece(long fromMs, long toMs) throws IOException {
            int a = (int) Math.min(frames, fromMs * rate / 1000 / 1024), z = (int) Math.min(frames, (toMs * rate / 1000 + 1023) / 1024);
            byte[] raw = new byte[(int) (at[z] - at[a])]; try (RandomAccessFile in = new RandomAccessFile(file, "r")) { in.seek(at[a]); in.readFully(raw); }
            return new Piece(raw, "audio/aac", a * 1024L * 1000 / rate, (z - a) * 1024L * 1000 / rate);
        }
    }

    // ---------------------------------------------------------------- M4A / MP4
    static final class Mp4 extends DeskAudioCut {
        long[] at; int[] sizes; int rate, channels, count, perFrame = 1024;
        Mp4(File f) throws IOException {
            super(f);
            try (RandomAccessFile in = new RandomAccessFile(f, "r")) {
                long[] moov = DeskTags.find(in, 0, in.length(), "moov"); if (moov == null) throw new IOException("Este ficheiro não tem som para transcrever.");
                for (long p = moov[0]; at == null; ) {
                    long[] trak = DeskTags.find(in, p, moov[1], "trak"); if (trak == null) break; p = trak[1];
                    long[] mdia = DeskTags.find(in, trak[0], trak[1], "mdia"); if (mdia == null) continue;
                    long[] hdlr = DeskTags.find(in, mdia[0], mdia[1], "hdlr"), minf = DeskTags.find(in, mdia[0], mdia[1], "minf"); if (hdlr == null || minf == null) continue;
                    in.seek(hdlr[0] + 8); if (in.readInt() != 0x736f756e) continue; // «soun»
                    long[] stbl = DeskTags.find(in, minf[0], minf[1], "stbl"); if (stbl != null) table(in, stbl);
                }
            }
            if (at == null) throw new IOException("Este ficheiro não tem som para transcrever.");
            durationMs = count * (long) perFrame * 1000 / rate;
        }
        void table(RandomAccessFile in, long[] stbl) throws IOException {
            long[] stsd = DeskTags.find(in, stbl[0], stbl[1], "stsd"), stsz = DeskTags.find(in, stbl[0], stbl[1], "stsz"), stsc = DeskTags.find(in, stbl[0], stbl[1], "stsc"), stco = DeskTags.find(in, stbl[0], stbl[1], "stco"), co64 = DeskTags.find(in, stbl[0], stbl[1], "co64"), stts = DeskTags.find(in, stbl[0], stbl[1], "stts");
            if (stsd == null || stsz == null || stsc == null || stco == null && co64 == null) throw new IOException("Ficheiro M4A incompleto.");
            byte[] d = bytes(in, stsd, 1 << 16); if (d.length < 16 || !new String(d, 12, 4, StandardCharsets.US_ASCII).equals("mp4a")) throw new IOException("Este M4A usa um formato (" + (d.length < 16 ? "?" : new String(d, 12, 4, StandardCharsets.US_ASCII).trim()) + ") que o Seeky não consegue transcrever no computador.");
            config(d); if (rate <= 0) throw new IOException("Ficheiro M4A sem a descrição do som.");
            if (stts != null) { byte[] t = bytes(in, stts, 64); if (t.length >= 16) { int step = DeskTags.int32(t, 12); if (step == 960 || step == 1024) perFrame = step; } }
            byte[] z = bytes(in, stsz, 1 << 26); int fixed = DeskTags.int32(z, 4); count = DeskTags.int32(z, 8); if (count < 0 || count > 1 << 24 || fixed == 0 && z.length < 12 + 4L * count) throw new IOException("Ficheiro M4A incompleto.");
            sizes = new int[count]; for (int i = 0; i < count; i++) sizes[i] = fixed > 0 ? fixed : DeskTags.int32(z, 12 + 4 * i);
            byte[] c = bytes(in, stsc, 1 << 26), o = bytes(in, stco != null ? stco : co64, 1 << 26); int runs = DeskTags.int32(c, 4), chunks = DeskTags.int32(o, 4); long[] where = new long[count];
            for (int chunk = 0, run = 0, sample = 0; chunk < chunks && sample < count; chunk++) {
                while (run + 1 < runs && DeskTags.int32(c, 8 + 12 * (run + 1)) <= chunk + 1) run++;
                long p = stco != null ? DeskTags.int32(o, 8 + 4 * chunk) & 0xffffffffL : (DeskTags.int32(o, 8 + 8 * chunk) & 0xffffffffL) << 32 | DeskTags.int32(o, 12 + 8 * chunk) & 0xffffffffL;
                for (int k = DeskTags.int32(c, 12 + 12 * run); k > 0 && sample < count; k--) { where[sample] = p; p += sizes[sample++]; }
            }
            at = where;
        }
        static byte[] bytes(RandomAccessFile in, long[] box, int most) throws IOException { byte[] b = new byte[(int) Math.min(most, box[1] - box[0])]; in.seek(box[0]); in.readFully(b); return b; }
        /** Frequência e canais, do AudioSpecificConfig dentro da caixa «esds». */
        void config(byte[] d) {
            for (int i = 16; i + 8 < d.length; i++) {
                if (d[i] != 'e' || d[i + 1] != 's' || d[i + 2] != 'd' || d[i + 3] != 's') continue;
                int p = i + 8, end = d.length;
                while (p + 2 < end) {
                    int tag = d[p++] & 255, len = 0; for (int k = 0; k < 4 && p < end; k++) { int b = d[p++] & 255; len = len << 7 | b & 127; if (b < 128) break; }
                    if (tag == 3) { int flags = d[p + 2] & 255; p += 3 + ((flags & 0x80) != 0 ? 2 : 0) + ((flags & 0x20) != 0 ? 2 : 0) + ((flags & 0x40) != 0 ? 1 + (d[p + 3] & 255) : 0); }
                    else if (tag == 4) p += 13;
                    else if (tag == 5 && len >= 2 && p + len <= end) {
                        java.math.BigInteger all = new java.math.BigInteger(1, Arrays.copyOfRange(d, p, p + len)); int[] at = {len * 8};
                        java.util.function.IntUnaryOperator bits = n -> { at[0] -= n; return at[0] < 0 ? 0 : all.shiftRight(at[0]).intValue() & (1 << n) - 1; };
                        if (bits.applyAsInt(5) == 31) bits.applyAsInt(6);
                        int f = bits.applyAsInt(4); rate = f == 15 ? bits.applyAsInt(24) : f < Adts.RATES.length ? Adts.RATES[f] : 0; channels = bits.applyAsInt(4); if (channels < 1 || channels > 7) channels = 2;
                        return;
                    } else p += len;
                }
            }
        }
        @Override Piece piece(long fromMs, long toMs) throws IOException {
            int a = (int) Math.min(count, fromMs * rate / 1000 / perFrame), z = (int) Math.min(count, (toMs * rate / 1000 + perFrame - 1) / perFrame); ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 20);
            try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
                for (int i = a; i < z; i++) { if (sizes[i] <= 0 || sizes[i] > 8184) continue; byte[] b = new byte[sizes[i]]; in.seek(at[i]); in.readFully(b); out.write(LyricsText.adts(b.length, rate, channels)); out.write(b); }
            }
            return new Piece(out.toByteArray(), "audio/aac", a * (long) perFrame * 1000 / rate, (z - a) * (long) perFrame * 1000 / rate);
        }
    }
}
