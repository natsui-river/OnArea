package ohiro.nest.onarea.actionbar;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 他プラグインが送るアクションバーに、エリア名を結合するためのロジック。
 *
 * ProtocolLib / PacketEvents のどちらにも依存しない（JSON 文字列の入出力だけを扱う）。
 * パケットリスナーは Netty スレッドから呼ばれるため、状態はすべて ConcurrentHashMap に持ち、
 * Bukkit API は一切呼ばない。
 *
 * 【状態】
 *   entries     : エリア内にいるプレイヤーの UUID → 表示するエリア名
 *   lastUpdate  : そのプレイヤーのアクションバーが最後に更新された時刻（自分・他プラグイン問わず）
 *   lastForeign : 他プラグインが「実際の内容のある」メッセージを送った最後の時刻
 *                 （空メッセージ・自分の送信・解釈できないものは含めない）
 *
 * 【なぜ2つの時刻を持つか】
 * 他プラグインが一定間隔で送ってくる場合、その合間にエリア名だけを単独で再送すると、
 * 「他プラグイン+エリア名」と「エリア名だけ」が交互に出てチカチカする。
 * そのため、他プラグインが最近送っている間は単独再送を控える（shouldRefill）。
 */
public final class ActionBarMerger {

    /** 自分が送ったパケットの目印（JSON の insertion に埋め込む。画面には出ない） */
    public static final String OWN_MARKER = "onarea:own";

    public enum Position { SUFFIX, PREFIX }

    private static final class Entry {
        /** 色コードを除いたエリア名。自分自身の送信かどうかの判定に使う */
        final String plainName;
        final String element;
        /** 単独表示用: {"text":"...","insertion":"onarea:own"} */
        final String own;

        Entry(String coloredName) {
            String quoted = quote(coloredName);
            this.plainName = stripColor(coloredName).trim();
            this.element = "{\"text\":" + quoted + "}";
            this.own = "{\"text\":" + quoted + ",\"insertion\":\"" + OWN_MARKER + "\"}";
        }
    }

    private final ConcurrentHashMap<UUID, Entry> entries    = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Long>  lastUpdate  = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Long>  lastForeign = new ConcurrentHashMap<>();

    private final Position position;
    private final String   separatorElement;

    public ActionBarMerger(Position position, String separator) {
        this.position = position;
        this.separatorElement = "{\"text\":" + quote(separator == null ? "" : separator) + "}";
    }

    /**
     * プレイヤーがエリアに入った（または別エリアへ移った）ことを記録する。
     * 更新時刻を消すので、次の再送判定では「すぐ送る」扱いになる。
     */
    public void setArea(UUID uuid, String coloredName) {
        entries.put(uuid, new Entry(coloredName));
        lastUpdate.remove(uuid);
        lastForeign.remove(uuid);
    }

    /** 同じエリア内で表示内容だけを差し替える（更新時刻は保つ。エリア外なら何もしない） */
    public void updateName(UUID uuid, String coloredName) {
        entries.computeIfPresent(uuid, (id, old) -> new Entry(coloredName));
    }

    public void clear(UUID uuid) {
        entries.remove(uuid);
        lastUpdate.remove(uuid);
        lastForeign.remove(uuid);
    }

    public void clearAll() {
        entries.clear();
        lastUpdate.clear();
        lastForeign.clear();
    }

    public boolean hasArea(UUID uuid) {
        return entries.containsKey(uuid);
    }

    /** 自分がアクションバーを送ったことを記録する（エリア外のプレイヤーは記録しない） */
    public void touch(UUID uuid) {
        record(uuid, false);
    }

    private void record(UUID uuid, boolean foreign) {
        long now = System.nanoTime();
        lastUpdate.put(uuid, now);
        if (foreign) {
            lastForeign.put(uuid, now);
        }
        // 記録中にエリアから出ていた場合は、残さない（メモリリーク防止）
        if (!entries.containsKey(uuid)) {
            lastUpdate.remove(uuid);
            lastForeign.remove(uuid);
        }
    }

    /**
     * エリア名を単独で再送すべきかどうか。
     *
     * 次の両方を満たすときだけ true:
     *  - 最後の更新（自分・他プラグイン問わず）から idleTicks 以上経過している
     *  - 他プラグインの有効なメッセージが、foreignQuietTicks 以上届いていない
     *
     * 後者は、他プラグインの送信間隔が idleTicks より長い場合に、
     * その合間へ割り込んで相手のメッセージを上書きしてしまうのを防ぐ。
     */
    public boolean shouldRefill(UUID uuid, long idleTicks, long foreignQuietTicks) {
        long now = System.nanoTime();
        Long any = lastUpdate.get(uuid);
        if (any != null && now - any < idleTicks * 50_000_000L) {
            return false;
        }
        Long foreign = lastForeign.get(uuid);
        return foreign == null || now - foreign >= foreignQuietTicks * 50_000_000L;
    }

    /**
     * 他プラグインのアクションバー（JSON）にエリア名を結合した JSON を返す。
     *
     * @return 結合後の JSON。書き換え不要（エリア外・自分の送信・解析不能）なら null
     */
    public String merge(UUID uuid, String foreignJson) {
        Entry e = entries.get(uuid);
        if (e == null || foreignJson == null) {
            return null;
        }
        if (foreignJson.contains(OWN_MARKER)) {
            record(uuid, false);
            return null;
        }

        Probe probe = Probe.parse(foreignJson);
        if (probe == null) {
            record(uuid, false);
            return null; // JSON として解釈できないものには触らない
        }

        String plain = stripColor(probe.text);
        // 目印が落ちていても、見える文字がエリア名と同じなら自分の送信とみなす
        // （Spigot は ACTION_BAR を送るときに装飾を落とすことがあるため）
        if (!probe.other && plain.trim().equals(e.plainName)) {
            record(uuid, false);
            return null;
        }
        if (!probe.other && plain.isEmpty()) {
            record(uuid, false);
            // 相手のメッセージは画面から消えたので、「他プラグインが最近送った」扱いも解除する。
            // 残しておくと、この直後のエリア名単独表示の再送が止まり、薄くなってしまう。
            lastForeign.remove(uuid);
            return e.own;
        }

        record(uuid, true);

        StringBuilder sb = new StringBuilder(foreignJson.length() + e.element.length() + 96);
        sb.append("{\"text\":\"\",\"insertion\":\"").append(OWN_MARKER).append("\",\"extra\":[");
        if (position == Position.PREFIX) {
            sb.append(e.element).append(',').append(separatorElement).append(',').append(foreignJson);
        } else {
            sb.append(foreignJson).append(',').append(separatorElement).append(',').append(e.element);
        }
        sb.append("]}");
        return sb.toString();
    }

    /** § + 1文字（色・装飾コード。hex の §x§r§r§g§g§b§b も含む）を取り除く */
    static String stripColor(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00A7' && i + 1 < s.length()) {
                i++;
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    static String quote(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n");  break;
                case '\r': sb.append("\\r");  break;
                case '\t': sb.append("\\t");  break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append('"').toString();
    }

    /**
     * チャットコンポーネント JSON から「見える文字」を取り出す最小限のパーサー。
     * Gson 等に依存しないよう自前で持つ。
     *
     * text と extra だけを辿る。translate / keybind / score などの文字列を生成しない
     * 内容を見つけたら other を立てる（「空に見えるが中身がある」メッセージを
     * 空扱いして潰さないため）。
     */
    private static final class Probe {
        private static final Set<String> OTHER_KEYS = new HashSet<>(Arrays.asList(
                "translate", "keybind", "score", "selector", "nbt",
                "object", "atlas", "sprite", "player"));

        final String text;
        final boolean other;

        private Probe(String text, boolean other) {
            this.text = text;
            this.other = other;
        }

        static Probe parse(String json) {
            Parser p = new Parser(json);
            try {
                StringBuilder sb = new StringBuilder();
                p.value(sb);
                p.ws();
                if (p.i != json.length()) {
                    return null;
                }
                return new Probe(sb.toString(), p.other);
            } catch (RuntimeException ex) {
                return null;
            }
        }

        private static final class Parser {
            private final String s;
            int i = 0;
            boolean other = false;

            Parser(String s) { this.s = s; }

            void ws() {
                while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
            }

            void expect(char c) {
                ws();
                if (s.charAt(i) != c) throw new IllegalStateException("expected " + c);
                i++;
            }

            void value(StringBuilder out) {
                ws();
                char c = s.charAt(i);
                if (c == '"') {
                    out.append(string());
                } else if (c == '{') {
                    object(out);
                } else if (c == '[') {
                    array(out);
                } else {
                    String lit = literal();
                    if (!"null".equals(lit)) out.append(lit); // 数値・真偽値も文字として表示される
                }
            }

            /** 値を読み飛ばす。中で見つけた other は反映しない */
            void skip() {
                boolean saved = other;
                value(new StringBuilder());
                other = saved;
            }

            void object(StringBuilder out) {
                expect('{');
                StringBuilder own = new StringBuilder();
                StringBuilder extra = new StringBuilder();
                ws();
                if (s.charAt(i) == '}') {
                    i++;
                    return;
                }
                while (true) {
                    ws();
                    String key = string();
                    expect(':');
                    if ("text".equals(key)) {
                        value(own);
                    } else if ("extra".equals(key)) {
                        value(extra);
                    } else {
                        if (OTHER_KEYS.contains(key)) other = true;
                        skip();
                    }
                    ws();
                    if (s.charAt(i) == ',') {
                        i++;
                        continue;
                    }
                    expect('}');
                    break;
                }
                out.append(own).append(extra); // 自分の text が先、extra が後
            }

            void array(StringBuilder out) {
                expect('[');
                ws();
                if (s.charAt(i) == ']') {
                    i++;
                    return;
                }
                while (true) {
                    value(out);
                    ws();
                    if (s.charAt(i) == ',') {
                        i++;
                        continue;
                    }
                    expect(']');
                    break;
                }
            }

            String string() {
                ws();
                if (s.charAt(i) != '"') throw new IllegalStateException("expected string");
                i++;
                StringBuilder sb = new StringBuilder();
                while (true) {
                    char c = s.charAt(i++);
                    if (c == '"') break;
                    if (c != '\\') {
                        sb.append(c);
                        continue;
                    }
                    char n = s.charAt(i++);
                    switch (n) {
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default: sb.append(n);
                    }
                }
                return sb.toString();
            }

            String literal() {
                int start = i;
                while (i < s.length() && ",]} \t\r\n".indexOf(s.charAt(i)) < 0) i++;
                if (start == i) throw new IllegalStateException("unexpected char");
                return s.substring(start, i);
            }
        }
    }
}
