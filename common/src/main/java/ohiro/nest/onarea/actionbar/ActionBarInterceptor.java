package ohiro.nest.onarea.actionbar;

/**
 * 送信されるアクションバーのパケットを横取りして、ActionBarMerger で書き換える層。
 * ProtocolLib / PacketEvents それぞれの実装がある。
 *
 * 実装クラスは各ライブラリの型を直接参照するため、ライブラリが有効でないときに
 * ロードしてはならない（ローダー側が有効確認をしてから生成する）。
 */
public interface ActionBarInterceptor {

    String getName();

    /** リスナーを登録する。@return 登録に成功したら true */
    boolean register();

    void unregister();
}
