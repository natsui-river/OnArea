package ohiro.nest.onarea.actionbar;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** エリア名を再送する周期処理。周期タスクの登録はローダー側で行う。 */
public final class ActionBarLoop implements Runnable {

    // standalone: 再送間隔（tick）
    // クライアントはアクションバーを送信から60tick表示するが、最後の20tickは徐々に薄くなる。
    // つまり送信から40tick経つと薄くなり始めるため、サーバーの遅延も考慮して
    // 余裕を持った20tick（1秒）ごとに送る。
    private static final long RESEND_INTERVAL_TICKS = 20L;

    // merge: 再送が必要かどうかを判定する間隔（tick）
    private static final long POLL_INTERVAL_TICKS = 5L;

    // merge: 最後の更新からこのtick数が経過したら、エリア名を単独で再送する。
    // 送信から40tick以降は薄くなり始めるため、判定間隔(5tick)の取りこぼしを見込んで30tick（1.5秒）。
    // 他プラグインがこれより短い間隔で送っている間は、エリア名は相手のパケットに乗って運ばれる。
    private static final long REFILL_AFTER_TICKS = 30L;

    // merge: 他プラグインのメッセージが最後に届いてから、このtick数が経つまでは単独再送しない。
    // 相手のメッセージの表示は送信から60tickで終わるため、それに送信間隔のゆらぎ分(10tick)を足した値。
    // 相手の送信間隔がこの値以内なら、エリア名だけが割り込むことはない。
    private static final long FOREIGN_QUIET_TICKS = 70L;

    private final ActionBarMerger merger;
    private final UUID uuid;
    private final boolean dynamic;
    private final Supplier<String> render;
    private final Consumer<String> send;
    private String text;
    private long runs;

    /** @param merger 結合しない場合は null */
    public ActionBarLoop(ActionBarMerger merger, UUID uuid, String displayName, String colored,
                         Supplier<String> render, Consumer<String> send) {
        this.merger = merger;
        this.uuid = uuid;
        // % を含む表示名は値が変わりうるので、約1秒ごとに置き換え直す
        this.dynamic = displayName.indexOf('%') >= 0;
        this.text = colored;
        this.render = render;
        this.send = send;
    }

    public long periodTicks() {
        return merger != null ? POLL_INTERVAL_TICKS : RESEND_INTERVAL_TICKS;
    }

    @Override
    public void run() {
        if (dynamic && runs > 0 && runs % (RESEND_INTERVAL_TICKS / periodTicks()) == 0) {
            text = render.get();
            if (merger != null) {
                merger.updateName(uuid, text);
            }
        }
        runs++;
        // merge では「最後の更新から一定時間経過」かつ「他プラグインが最近送っていない」ときだけ送る。
        // エリア登録直後は記録が空なので、初回はすぐ送られる。
        if (merger == null || merger.shouldRefill(uuid, REFILL_AFTER_TICKS, FOREIGN_QUIET_TICKS)) {
            send.accept(text);
        }
    }
}
