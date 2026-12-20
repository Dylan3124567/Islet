package dylan.islet.coop.local;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

//the network inside a libretranslate language file, in plain java. does the same math ctranslate2 does
class Brain {
    private static final int BEAM = 4; //how many sentences it keeps in mind, same as libretranslate
    private static final float SHORT = 0.2f; //long ones would lose otherwise
    private static final int BLOCK = 2048; //rows at once, so they stay in the cache

    //turned on its side, adding up whole columns is the only way java does several at once
    private record Grid(int rows, int columns, byte[] turned, float[] full, float[] scale, float[] bias) {
        void times(float[] x, int at, float[] out, int to) {
            Arrays.fill(out, to, to + rows, 0);
            for (int from = 0; from < rows; from += BLOCK) {
                int end = Math.min(rows, from + BLOCK);
                for (int c = 0; c < columns; c++) {
                    if (x[at + c] == 0) continue;
                    if (turned != null) add(turned, c * rows + from, x[at + c], out, to + from, end - from);
                    else add(full, c * rows + from, x[at + c], out, to + from, end - from);
                }
            }
            for (int r = 0; r < rows; r++) out[to + r] = out[to + r] * scale[r] + (bias == null ? 0 : bias[r]);
        }

        private static void add(byte[] w, int from, float x, float[] out, int to, int count) {
            for (int i = 0; i < count; i++) out[to + i] += w[from + i] * x;
        }

        private static void add(float[] w, int from, float x, float[] out, int to, int count) {
            for (int i = 0; i < count; i++) out[to + i] += w[from + i] * x;
        }

        //one row, thats what a word looks like to it
        void row(int r, float times, float[] out, int to) {
            for (int c = 0; c < columns; c++) out[to + c] = (turned != null ? turned[c * rows + r] : full[c * rows + r]) * scale[r] * times;
        }
    }

    private record Norm(float[] gamma, float[] beta) {
        void apply(float[] x, int at, float[] out, int to) {
            int size = gamma.length;
            float mean = 0;
            for (int i = 0; i < size; i++) mean += x[at + i];
            mean /= size;
            float spread = 0;
            for (int i = 0; i < size; i++) spread += (x[at + i] - mean) * (x[at + i] - mean);
            float by = (float) (1 / Math.sqrt(spread / size + 1e-5f));
            for (int i = 0; i < size; i++) out[to + i] = (x[at + i] - mean) * by * gamma[i] + beta[i];
        }
    }

    private record Variable(int[] shape, int kind, ByteBuffer data) {
    }

    //looks from one place at all the others. near and far are how the distance counts, null when the words carry their place themselves
    private record Attention(Norm norm, Grid in, Grid memory, Grid out, float[] near, float[] far, int reach) {
    }

    private record Layer(Attention self, Attention across, Norm norm, Grid wide, Grid narrow) {
    }

    //what one half of the network is made of
    private record Half(Grid words, float[] places, List<Layer> layers, Norm norm, int activation, float loud, boolean normFirst, boolean startEmpty) {
    }

    //keys and values of everything written so far, or of the sentence its translating
    private static class Seen {
        float[] keys = new float[0];
        float[] values = new float[0];
        int count;

        Seen copy() {
            Seen out = new Seen();
            out.keys = keys.clone();
            out.values = values.clone();
            out.count = count;
            return out;
        }

        void add(float[] both, int size) {
            if (keys.length < (count + 1) * size) {
                keys = Arrays.copyOf(keys, (count + 8) * size * 2);
                values = Arrays.copyOf(values, keys.length);
            }
            System.arraycopy(both, 0, keys, count * size, size);
            System.arraycopy(both, size, values, count * size, size);
            count++;
        }
    }

    private static class Idea {
        final List<Integer> words = new ArrayList<>();
        Seen[] seen;
        float score;
    }

    private final Map<String, Variable> variables = new HashMap<>();
    private final Map<Variable, byte[]> turnedOnce = new IdentityHashMap<>(); //the words are used in three places
    private final Half reader;
    private final Half writer;
    private final Grid last;
    private final int size;
    private final int heads;

    Brain(ByteBuffer file) {
        file.order(ByteOrder.LITTLE_ENDIAN);
        int version = file.getInt();
        if (version < 4 || version > 6) throw new IllegalArgumentException("cant read version " + version);
        text(file);
        file.getInt();
        for (int i = file.getInt(); i > 0; i--) {
            String name = text(file);
            int[] shape = new int[file.get()];
            for (int d = 0; d < shape.length; d++) shape[d] = file.getInt();
            int kind = file.get();
            int bytes = file.getInt();
            variables.put(name, new Variable(shape, kind, file.slice(file.position(), bytes).order(ByteOrder.LITTLE_ENDIAN)));
            file.position(file.position() + bytes);
        }
        for (int i = file.getInt(); i > 0; i--) {
            String name = text(file), same = text(file);
            variables.put(name, variables.get(same));
            variables.computeIfAbsent(name + "_scale", n -> variables.get(same + "_scale")); //this one isnt on the list
        }

        reader = half("encoder", variables.containsKey("encoder/embeddings_0/weight") ? "encoder/embeddings_0" : "encoder/embeddings");
        writer = half("decoder", "decoder/embeddings");
        last = grid("decoder/projection");
        size = reader.words().columns();
        heads = (int) number("encoder/num_heads", 8);
        variables.clear();
        turnedOnce.clear();
    }

    private static String text(ByteBuffer file) {
        byte[] out = new byte[file.getShort()];
        file.get(out);
        return new String(out, 0, out.length - 1, StandardCharsets.UTF_8);
    }

    private float number(String name, float normal) {
        return variables.containsKey(name) ? floats(name)[0] : normal;
    }

    private float[] floats(String name) {
        Variable v = variables.get(name);
        if (v == null) return null;
        int count = 1;
        for (int d : v.shape()) count *= d;
        float[] out = new float[count];
        for (int i = 0; i < count; i++) out[i] = one(v, i);
        return out;
    }

    private static float one(Variable v, int i) {
        return switch (v.kind()) {
            case 0 -> v.data().getFloat(i * 4);
            case 1 -> v.data().get(i);
            case 2 -> v.data().getShort(i * 2);
            case 3 -> v.data().getInt(i * 4);
            case 4 -> Float.float16ToFloat(v.data().getShort(i * 2));
            default -> throw new IllegalArgumentException("cant read numbers of kind " + v.kind());
        };
    }

    private Half half(String name, String words) {
        List<Layer> layers = new ArrayList<>();
        for (int i = 0; variables.containsKey(name + "/layer_" + i + "/ffn/linear_0/weight"); i++) {
            String layer = name + "/layer_" + i;
            layers.add(new Layer(attention(layer + "/self_attention"), attention(layer + "/attention"), norm(layer + "/ffn/layer_norm"), grid(layer + "/ffn/linear_0"), grid(layer + "/ffn/linear_1")));
        }
        Grid grid = grid(words);
        boolean loud = number(name + "/scale_embeddings", number(words + "/multiply_by_sqrt_depth", 1)) != 0;
        return new Half(grid, floats(name + "/position_encodings/encodings"), layers, norm(name + "/layer_norm"), (int) number(name + "/activation", 0), loud ? (float) Math.sqrt(grid.columns()) : 1, number(name + "/pre_norm", 1) != 0, number(name + "/start_from_zero_embedding", 0) != 0);
    }

    private Attention attention(String name) {
        if (!variables.containsKey(name + "/linear_0/weight")) return null;
        boolean across = variables.containsKey(name + "/linear_2/weight");
        float[] near = floats(name + "/relative_position_keys");
        int reach = near == null ? 0 : variables.get(name + "/relative_position_keys").shape()[0] / 2;
        return new Attention(norm(name + "/layer_norm"), grid(name + "/linear_0"), across ? grid(name + "/linear_1") : null, grid(name + (across ? "/linear_2" : "/linear_1")), near, floats(name + "/relative_position_values"), reach);
    }

    private Norm norm(String name) {
        return variables.containsKey(name + "/gamma") ? new Norm(floats(name + "/gamma"), floats(name + "/beta")) : null;
    }

    private Grid grid(String name) {
        Variable v = variables.get(name + "/weight");
        int rows = v.shape()[0];
        int columns = v.shape()[1];
        float[] given = floats(name + "/weight_scale");
        float[] scale = new float[rows];
        for (int r = 0; r < rows; r++) scale[r] = given == null ? 1 : 1 / given[given.length == 1 ? 0 : r];
        if (v.kind() == 1) return new Grid(rows, columns, turnedOnce.computeIfAbsent(v, Brain::turn), null, scale, floats(name + "/bias"));
        float[] full = new float[rows * columns];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) full[c * rows + r] = one(v, r * columns + c);
        }
        return new Grid(rows, columns, null, full, scale, floats(name + "/bias"));
    }

    private static byte[] turn(Variable v) {
        int rows = v.shape()[0], columns = v.shape()[1];
        byte[] row = new byte[columns], out = new byte[rows * columns];
        for (int r = 0; r < rows; r++) {
            v.data().get(r * columns, row);
            for (int c = 0; c < columns; c++) out[c * rows + r] = row[c];
        }
        return out;
    }

    private float[] word(Half half, int id, int at) {
        float[] out = new float[size];
        if (at > 0 || !half.startEmpty()) half.words().row(id, half.loud(), out, 0);
        if (half.places() != null) for (int i = 0; i < size; i++) out[i] += half.places()[at * size + i];
        return out;
    }

    private float[] ready(Norm norm, boolean first, float[] x) {
        if (!first) return x;
        float[] out = new float[size];
        norm.apply(x, 0, out, 0);
        return out;
    }

    private void finish(Norm norm, boolean first, float[] x, float[] more) {
        for (int i = 0; i < size; i++) x[i] += more[i];
        if (!first) norm.apply(x, 0, x, 0);
    }

    //adds what one place learns from looking at the others
    private void look(Attention a, boolean first, float[] x, float[] query, Seen seen, int at) {
        int wide = size / heads;
        float[] sum = new float[size];
        float[] weights = new float[seen.count];
        float by = (float) (1 / Math.sqrt(wide));
        for (int h = 0; h < heads; h++) {
            float most = Float.NEGATIVE_INFINITY;
            for (int i = 0; i < seen.count; i++) {
                float dot = 0;
                int key = i * size + h * wide;
                int far = a.near() == null ? 0 : (Math.clamp(i - at, -a.reach(), a.reach()) + a.reach()) * wide;
                for (int d = 0; d < wide; d++) dot += query[h * wide + d] * (seen.keys[key + d] + (a.near() == null ? 0 : a.near()[far + d]));
                weights[i] = dot * by;
                most = Math.max(most, weights[i]);
            }
            float total = 0;
            for (int i = 0; i < seen.count; i++) total += weights[i] = (float) Math.exp(weights[i] - most);
            for (int i = 0; i < seen.count; i++) {
                float w = weights[i] / total;
                int value = i * size + h * wide;
                int far = a.far() == null ? 0 : (Math.clamp(i - at, -a.reach(), a.reach()) + a.reach()) * wide;
                for (int d = 0; d < wide; d++) sum[h * wide + d] += w * (seen.values[value + d] + (a.far() == null ? 0 : a.far()[far + d]));
            }
        }
        float[] out = new float[size];
        a.out().times(sum, 0, out, 0);
        finish(a.norm(), first, x, out);
    }

    private void think(Layer layer, Half half, float[] x) {
        float[] wide = new float[layer.wide().rows()];
        layer.wide().times(ready(layer.norm(), half.normFirst(), x), 0, wide, 0);
        for (int i = 0; i < wide.length; i++) wide[i] = active(wide[i], half.activation());
        float[] out = new float[size];
        layer.narrow().times(wide, 0, out, 0);
        finish(layer.norm(), half.normFirst(), x, out);
    }

    private static float active(float x, int kind) {
        return switch (kind) {
            case 0 -> Math.max(0, x);
            case 2 -> (float) (x / (1 + Math.exp(-x)));
            case 1, 3 -> (float) (0.5 * x * (1 + Math.tanh(Math.sqrt(2 / Math.PI) * (x + 0.044715 * x * x * x))));
            default -> throw new IllegalArgumentException("dont know activation " + kind);
        };
    }

    //reads the whole sentence, gives back what every layer of the writer wants to look at
    private Seen[] read(int[] ids) {
        float[][] x = new float[ids.length][];
        for (int i = 0; i < ids.length; i++) x[i] = word(reader, ids[i], i);
        for (Layer layer : reader.layers()) {
            Seen seen = new Seen();
            float[][] three = new float[ids.length][size * 3];
            float[] both = new float[size * 2];
            for (int i = 0; i < ids.length; i++) {
                layer.self().in().times(ready(layer.self().norm(), reader.normFirst(), x[i]), 0, three[i], 0);
                System.arraycopy(three[i], size, both, 0, size * 2);
                seen.add(both, size);
            }
            for (int i = 0; i < ids.length; i++) {
                look(layer.self(), reader.normFirst(), x[i], three[i], seen, i);
                think(layer, reader, x[i]);
            }
        }
        Seen[] out = new Seen[writer.layers().size()];
        float[] both = new float[size * 2];
        for (int l = 0; l < out.length; l++) out[l] = new Seen();
        for (float[] place : x) {
            float[] calm = ready(reader.norm(), reader.norm() != null, place);
            for (int l = 0; l < out.length; l++) {
                writer.layers().get(l).across().memory().times(calm, 0, both, 0);
                out[l].add(both, size);
            }
        }
        return out;
    }

    //how likely every word is to come next, as logarithms
    private float[] next(Idea idea, int word, Seen[] sentence) {
        int at = idea.seen[0].count;
        float[] x = word(writer, word, at);
        float[] three = new float[size * 3];
        float[] both = new float[size * 2];
        for (int l = 0; l < writer.layers().size(); l++) {
            Layer layer = writer.layers().get(l);
            layer.self().in().times(ready(layer.self().norm(), writer.normFirst(), x), 0, three, 0);
            System.arraycopy(three, size, both, 0, size * 2);
            idea.seen[l].add(both, size);
            look(layer.self(), writer.normFirst(), x, three, idea.seen[l], at);
            layer.across().in().times(ready(layer.across().norm(), writer.normFirst(), x), 0, three, 0);
            look(layer.across(), writer.normFirst(), x, three, sentence[l], 0);
            think(layer, writer, x);
        }
        float[] out = new float[last.rows()];
        last.times(ready(writer.norm(), writer.norm() != null, x), 0, out, 0);
        float most = Float.NEGATIVE_INFINITY;
        for (float v : out) most = Math.max(most, v);
        double total = 0;
        for (float v : out) total += Math.exp(v - most);
        float off = most + (float) Math.log(total);
        for (int i = 0; i < out.length; i++) out[i] -= off;
        return out;
    }

    //the same three pieces twice means its stuck
    private static boolean again(List<Integer> words, int next) {
        int size = words.size();
        for (int i = 0; i + 2 < size; i++) {
            if (words.get(i + 2) == next && words.get(i).equals(words.get(size - 2)) && words.get(i + 1).equals(words.get(size - 1))) return true;
        }
        return false;
    }

    //keeps the best few sentences going until one of them is done and nothing better can come
    List<Integer> translate(int[] ids, int start, int end, int unknown) {
        Seen[] sentence = read(ids);
        Idea first = new Idea();
        first.seen = new Seen[writer.layers().size()];
        for (int l = 0; l < first.seen.length; l++) first.seen[l] = new Seen();
        List<Idea> ideas = List.of(first);
        Idea best = null;
        float highest = Float.NEGATIVE_INFINITY;
        int longest = Math.min(250, ids.length * 3 + 10);
        for (int step = 0; step < longest; step++) {
            List<float[]> found = new ArrayList<>(); //score, which idea, which word
            for (int i = 0; i < ideas.size(); i++) {
                Idea idea = ideas.get(i);
                float[] likely = next(idea, idea.words.isEmpty() ? start : idea.words.getLast(), sentence);
                likely[unknown] = Float.NEGATIVE_INFINITY;
                for (int n = 0; n < BEAM * 2; n++) {
                    int top = 0;
                    for (int w = 1; w < likely.length; w++) if (likely[w] > likely[top]) top = w;
                    found.add(new float[] {idea.score + likely[top], i, top});
                    likely[top] = Float.NEGATIVE_INFINITY;
                }
            }
            found.sort((a, b) -> Float.compare(b[0], a[0]));
            List<Idea> going = new ArrayList<>();
            for (float[] one : found) {
                if (going.size() == BEAM) break;
                Idea from = ideas.get((int) one[1]);
                if ((int) one[2] == end) {
                    float score = one[0] / (float) Math.pow(Math.max(1, from.words.size()), SHORT);
                    if (score <= highest) continue;
                    highest = score;
                    best = new Idea();
                    best.words.addAll(from.words);
                    continue;
                }
                if (again(from.words, (int) one[2])) continue;
                Idea idea = new Idea();
                idea.words.addAll(from.words);
                idea.words.add((int) one[2]);
                idea.score = one[0];
                idea.seen = new Seen[from.seen.length];
                for (int l = 0; l < idea.seen.length; l++) idea.seen[l] = from.seen[l].copy();
                going.add(idea);
            }
            ideas = going;
            if (ideas.isEmpty() || best != null && ideas.getFirst().score / (float) Math.pow(longest, SHORT) < highest) break;
        }
        return best != null ? best.words : ideas.isEmpty() ? List.of() : ideas.getFirst().words;
    }
}
