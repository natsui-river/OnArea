package ohiro.nest.onarea.core;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * config.yml のバージョン移行を担うクラス。
 *
 * 【バージョンを上げるときの手順】
 *   1. JAR 内の config.yml に新しいキーを追加し、config-version の値を上げる。
 *   2. LATEST_VERSION の値を合わせて上げる。
 *   3. migrate() の switch に新しいケースを追加し、旧バージョン → 新バージョンへの
 *      キー変換ロジックを記述する。
 *      （キー名変更・削除・デフォルト値変更などを書く。追加だけなら何も書かなくてよい。）
 */
public class ConfigMigrator {

    public interface Host {
        ConfigNode config();
        void resetToDefault();
        void save();
    }

    /** JAR 内 config.yml に記載されているバージョン番号と常に一致させること */
    private static final int LATEST_VERSION = 3;

    private final Logger logger;
    private final Host host;

    public ConfigMigrator(Logger logger, Host host) {
        this.logger = logger;
        this.host = host;
    }

    /**
     * 必要であれば config.yml を移行する。
     *
     * <ul>
     *   <li>config.yml が存在しない → {@code saveDefaultConfig()} で新規作成（呼び出し元が済ませていること）</li>
     *   <li>バージョンが最新 → 何もしない</li>
     *   <li>バージョンが古い → 既存値を退避 → 新ファイルで上書き → 退避値を書き戻す</li>
     * </ul>
     *
     * @return 移行が実行された場合 true
     */
    public boolean migrateIfNeeded() {
        ConfigNode config = host.config();
        int currentVersion = config.getInt("config-version", 0);
        if (currentVersion >= LATEST_VERSION) return false;

        logger.info("[ConfigMigrator] config.yml を v" + currentVersion
                + " → v" + LATEST_VERSION + " へ更新します。既存の設定値は引き継がれます。");

        Map<String, Object> saved = new LinkedHashMap<>();
        for (String key : config.keys()) {
            // isSection() が true のキーはセクション自体なので値は持たない
            if (!config.isSection(key)) saved.put(key, config.get(key));
        }

        migrate(saved, currentVersion);
        host.resetToDefault();

        ConfigNode newConfig = host.config();
        for (Map.Entry<String, Object> entry : saved.entrySet()) {
            // 新しい config.yml に存在するキーだけ書き戻す（廃止キーを復活させない）
            if (newConfig.isSet(entry.getKey())) {
                newConfig.set(entry.getKey(), entry.getValue());
            }
        }

        // config-version は常に最新値を維持する（書き戻し対象外）
        newConfig.set("config-version", LATEST_VERSION);
        host.save();

        logger.info("[ConfigMigrator] config.yml の更新が完了しました。");
        return true;
    }

    /**
     * {@code from} 以降の各バージョン差分を順番に適用する。
     * キーのリネームや削除など、「値の移し替え」が必要な変更をここに記述する。
     *
     * @param saved   退避済みの旧設定値マップ（キーを変更するとそのまま新設定に書き戻される）
     * @param from    現在（古い）バージョン番号
     */
    private void migrate(Map<String, Object> saved, int from) {
        switch (from) {
            case 0:
                // fall through
            case 1:
                // fall through
            case 2:
                break;
            default:
                break;
        }
    }
}
