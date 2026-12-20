package dylan.islet.coop.local;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

//cuts a sentence into the pieces the network knows, and puts them back together. reads a sentencepiece file
class Pieces {
    private static final char SPACE = '▁';
    private static final int NORMAL = 1;
    private static final int OWN = 4; //user defined
    private static final int BPE = 2;

    private final Map<String, Float> scores = new HashMap<>();
    private int longest;
    private float worst;
    private boolean merges;

    Pieces(byte[] file) {
        ByteBuffer in = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
        while (in.hasRemaining()) {
            int tag = (int) number(in);
            if (tag == (1 << 3 | 2)) piece(part(in));
            else if (tag == (2 << 3 | 2)) trainer(part(in));
            else skip(in, tag);
        }
    }

    private void piece(ByteBuffer in) {
        String text = "";
        float score = 0;
        int kind = NORMAL;
        while (in.hasRemaining()) {
            int tag = (int) number(in);
            if (tag == (1 << 3 | 2)) text = StandardCharsets.UTF_8.decode(part(in)).toString();
            else if (tag == (2 << 3 | 5)) score = in.getFloat();
            else if (tag == 3 << 3) kind = (int) number(in);
            else skip(in, tag);
        }
        if (kind != NORMAL && kind != OWN) return;
        scores.put(text, score);
        longest = Math.max(longest, text.length());
        worst = Math.min(worst, score);
    }

    private void trainer(ByteBuffer in) {
        while (in.hasRemaining()) {
            int tag = (int) number(in);
            if (tag == 3 << 3) merges = number(in) == BPE;
            else skip(in, tag);
        }
    }

    private static long number(ByteBuffer in) {
        long out = 0;
        for (int shift = 0; ; shift += 7) {
            byte b = in.get();
            out |= (long) (b & 127) << shift;
            if (b >= 0) return out;
        }
    }

    private static ByteBuffer part(ByteBuffer in) {
        int length = (int) number(in);
        ByteBuffer out = in.slice(in.position(), length).order(ByteOrder.LITTLE_ENDIAN);
        in.position(in.position() + length);
        return out;
    }

    private static void skip(ByteBuffer in, int tag) {
        switch (tag & 7) {
            case 0 -> number(in);
            case 1 -> in.position(in.position() + 8);
            case 2 -> part(in);
            case 5 -> in.position(in.position() + 4);
            default -> throw new IllegalArgumentException("not a sentencepiece file");
        }
    }

    float common(String word) {
        return scores.getOrDefault(SPACE + word.toLowerCase(Locale.ROOT), Float.NEGATIVE_INFINITY);
    }

    List<String> cut(String text) {
        String clean = SPACE + Normalizer.normalize(text, Normalizer.Form.NFKC).strip().replaceAll("\\s+", " ").replace(' ', SPACE);
        return merges ? merge(clean) : best(clean);
    }

    //the cut with the highest score
    private List<String> best(String text) {
        int length = text.length();
        float[] score = new float[length + 1];
        int[] from = new int[length + 1];
        Arrays.fill(score, Float.NEGATIVE_INFINITY);
        score[0] = 0;
        for (int at = 0; at < length; at++) {
            if (score[at] == Float.NEGATIVE_INFINITY) continue;
            for (int end = at + 1; end <= Math.min(length, at + longest); end++) {
                Float found = scores.get(text.substring(at, end));
                if (found != null) reach(score, from, at, end, score[at] + found);
            }
            //letters it doesnt know stay whole
            reach(score, from, at, at + Character.charCount(text.codePointAt(at)), score[at] + worst - 10);
        }
        List<String> out = new ArrayList<>();
        for (int end = length; end > 0; end = from[end]) out.add(text.substring(from[end], end));
        return out.reversed();
    }

    private static void reach(float[] score, int[] from, int at, int end, float sum) {
        if (sum <= score[end]) return;
        score[end] = sum;
        from[end] = at;
    }

    //starts with letters and joins the two with the highest score until nothing fits
    private List<String> merge(String text) {
        List<String> out = new ArrayList<>(text.codePoints().mapToObj(Character::toString).toList());
        while (true) {
            int at = -1;
            float highest = Float.NEGATIVE_INFINITY;
            for (int i = 0; i + 1 < out.size(); i++) {
                Float found = scores.get(out.get(i) + out.get(i + 1));
                if (found == null || found <= highest) continue;
                highest = found;
                at = i;
            }
            if (at < 0) return out;
            out.set(at, out.get(at) + out.remove(at + 1));
        }
    }

    static String join(List<String> pieces) {
        return String.join("", pieces).replace(SPACE, ' ').strip();
    }
}
