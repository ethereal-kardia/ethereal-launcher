# Ethereal Launcher

自作のAndroid用ホームアプリ（ランチャー）。Kotlin + Jetpack Compose 製、広告なし・テレメトリなし。現在 v0.99.130。

## ダウンロード（APK）

- リリースページ: https://github.com/ethereal-kardia/ethereal-launcher/releases/latest
- スマホ表示ではページ下部の「Assets」が折りたたまれている場合があるため、展開して `ethereal-launcher-x.x.x.apk` をダウンロードする

## 特徴（現状）

### ホーム
- 壁紙を透かす透過ホーム。上部に時計（HH:mm / 40sp）と日付（長押しで非表示可）、検索バー
- **ページ式ホーム**: 横ページ・縦ページともに最大99ページ（縦横独立）。`PageSnapFlingBehavior` による fling 初速引き継ぎ1ページスナップ＋着地スプリング。各ページは左右 8dp 余白込みのサブグリッド（4分割／セル）単位で管理
  - ページ端までアイコン/ウィジェットをドラッグすると自動でページ送り（1ドラッグ1ページ）。最終ページの端では新しいページを自動作成
  - ページインジケータ（ドット）: 黒半透明ピル背景付き、タップで該当ページへ移動。ドラッグ中は `2 / 3` のページ番号ピルを表示
  - ホームメニューから横ページの追加・最後のページを削除（アイテム/ウィジェットが残っている場合は削除をガード）、縦ページの追加・最後の縦ページを削除
- **縦横完全独立レイアウト＆PC高密度対応**: ホームの列数（2〜100）・行数（3〜100）・ページ数（最大99）・アイコン大きさ（7段階 `-2..4` / 最小22dp）・ドック・時計/検索表示・アイコン/ウィジェット配置は縦画面と横画面で完全に独立して保存。列数・行数は数値直接入力に対応し、高密度時はグリッドのガイド線を間引きして見やすさを維持。グリッド列数を変更してもページ境界は保持される
- ホームのアイコン/フォルダは長押しでつかんで指に自由追従、離した位置のグリッドへスプリング着地。ドロップ先が埋まっていれば同じページの一番近い空きマスへ
- ホームのアイコンを別のアイコンに重ねてドロップ→フォルダ作成、フォルダに重ねてドロップ→そのフォルダへ追加
- ゴミ箱へドラッグでホームから削除（ウィジェットは6秒以内 Undo で元の位置に復元）
- 余白ダブルタップで画面オフ（空ホームでも動作。アクセシビリティサービス `ScreenLockService` の許可が必要）
- 余白長押しでホームメニュー（設定 / ウィジェットを追加 / ホームにフォルダを作成 / アプリ一覧アイコンをホームに追加 / ドックのアプリを選択 / 非表示のアプリを選択 / このページを削除 / 縦ページを追加 / 最後の縦ページを削除）
- ホーム上の2本指スワイプ: 下で通知シェード、上でドロワー
- ホームでピンチイン→メニュー（ウィジェット/アイコン配置のオーバービュー付き: 空ページには「空」表示、サムネイルタップで移動、横ページの左右矢印での並び替え、空ページには×ボタンでの削除、サムネイル長押しでのページ削除、縦ページが2枚以上のときは各縦ページが別サムネイルで表示）、ピンチアウトでメニューを閉じる
- ステータスバー文字色（白 / 黒 / 自動）とナビゲーションボタン（戻る / ホーム / 履歴）の表示を設定可能
- アイコン/フォルダのカスタム表示名とアイコンごとのラベル表示 ON/OFF（`ItemCustomStore`）に対応
- ショートカットピン留め: ブラウザ等からホームへショートカットをピン留め（`PinShortcutActivity` / レガシー INSTALL_SHORTCUT ブロードキャストは `LegacyShortcutReceiver` が受信）

### ドック
- ホームの四辺に置けるドック（表示 ON/OFF、位置（下・上・左・右）、段数、1段のアイコン数、背景などは縦画面/横画面で独立設定）
- 段数 1〜4、1段あたりのアイコン数 2〜20個（高密度アイコン自動フィット）。太さは段数・アイコンサイズから自動調整
- ドックのアプリ名表示 ON/OFF、背景色（白 / 黒 / 濃紺 / シアン / 透明）、背景の濃さ（薄め / 中 / 濃め / 不透明）
- ホームからアイコンをドックへドラッグして追加（ホバーでハイライト）。ドックから外へドラッグするとホームの離した位置へ着地
- ドック内は長押しドラッグで並び替え（多段ドックの上下段跨ぎ2D並び替え対応）
- スクロール追従（固定／ドックごと追従）を設定で切替

### ドロワー
- 右下ボタン / 検索バー / ヘッダー上スワイプ / 2本指上スワイプ / ダブルタップで開く（スワイプ系は設定「スワイプでドロワーを開く」でOFF可）。指に追従するインタラクティブ開き
- 検索欄フィルタ: NFKC正規化＋小文字化＋カタカナ→ひらがなで一致（「かめら」で「カメラ」、「ｇｏｏｇｌｅ」で「Google」）。空白区切りAND、前方一致→単語境界→部分一致の関連度順（`SearchUtil.rank`）を維持して表示。IME 検索キーで先頭候補を即起動。フォルダ名も対象
- 最近使ったアプリ行（最大12件、非表示アプリは自動除外、設定で表示切替）
- 列数 2〜20（縦横独立して保存）
- 名前順（五十音）ソート設定。右端に五十音/ABCインデックスバー（**タップ＆なぞりスクロール対応＋中央フローティング文字チップ表示**、濁点「ゔ」は「あ」行、数字・その他は「#/他」）。※漢字で始まるアプリは「他」に入る
- 長押しドラッグで並び替え、レイアウト編集（複数選択→フォルダ作成/非表示）
- **ドロワーのアプリを長押し→そのままホームへドラッグ**して配置（検索結果からそのままドラッグ配置にも対応、指追従ゴースト、離した位置に着地してドロワーを閉じる）

### フォルダ / アプリ管理
- フォルダ: 開いた画面で長押しドラッグ並び替え、**フォルダ内アプリアイコンの長押しメニュー**、編集・リネーム・削除。移動・削除で空になったフォルダは自動整理。ドロワー/ホームで別管理
- アイコン長押しで「アプリ情報」「アンインストール」「ホームに追加/外す」「ドックに追加/外す」「フォルダへ移動」「非表示にする」、アプリショートカット一覧（有効・rank順・最大6件）
- 非表示アプリ管理: 通常アプリの非表示は従来どおり動作。アプリの無効化/有効化・一括アンインストールのUIは用意されているが、`AppAdmin` の `su` による特権無効化・一括アンインストールは Play プロテクト誤検知対策のため現在無効化中（スタブ）

### ウィジェット
- AppWidgetHost によるウィジェット表示。ピッカーは IO スレッド非同期読込・日本語正規化ソート・同名パッケージ統合・`LruCache` プレビューキャッシュ＆API 31+ `previewLayout` Main スレッド安全描画
- 新規追加時は現在ページ中央に浮遊配置→長押しドラッグで任意位置へ配置（ページ境界をまたがない・アイコン/ウィジェット衝突時は赤枠表示・ゴミ箱へドロップで削除＋6秒Undo）
- **8方向ハンドル**（上下左右 + 四隅）でリサイズ。スナップ単位は設定「配置の細かさ」で 1セル / 1/2 / 1/4 セルから選択（既定 1/2）。スナップ時に触覚フィードバック（`TextHandleMove`）
- 重なりは相手を同一ページ内の空きマスへ押しのけるか元位置へ戻す（アイコン衝突時は押しのけず元位置へ）。ロック / 削除（6秒以内 Undo で元の位置に復元）
- 余白は設定から（0〜32dp、既定 0 = 隙間なく）。変更すると提供元へサイズを再通知
- ウィジェット内スクロール対応（触れている間はホーム側のスクロールを止める）
- 編集モード / 浮遊ウィジェット / ロック解除バーは Back キーで抜けられる

### 設定 / その他
- 設定画面（ホーム右上ギア / ドロワー検索行のギア / ホームメニューから）:
  - ヘッダーに現在の向きバッジ（`縦画面` / `横画面`）を表示
  - ホーム: 列数・行数・横ページ数・縦ページ数（縦横別・数値直接入力）、時計/検索バー/アプリ名（ホーム・ドロワー別）の表示、アイコンの大きさ7段階、ステータスバーの文字色（白 / 黒 / 自動）、ナビゲーションボタン表示（戻る / ホーム / 履歴）、ダブルタップで画面オフ
  - ドロワー: 列数（2〜20）、アプリ名表示、スワイプでドロワー、名前順、最近使ったアプリ行
  - ドック: 表示 ON/OFF、段数、1段のアイコン数、アプリ名表示、背景色/濃さ、位置（縦横別）、スクロール追従
  - ウィジェット: 余白（0〜32dp）、配置の細かさ（1セル / 1/2 / 1/4）
  - 権限の案内（不足権限 Warning カードから設定画面へ遷移）
  - アップデート: 現在バージョン常時表示、更新の確認・更新
  - バックアップ/復元、診断（クラッシュログ＋Android 11+ `ApplicationExitInfo` のコピー・消去）
- バックアップ/復元（SAF、JSON、IO スレッド実行）: `app == "ethereal"` 検証付きで設定・ホーム配置・フォルダ・お気に入り・ドック・非表示アプリ・ドロワー順・カスタム表示名/ラベル表示（`ItemCustomStore`）を保存・完全復元（復元直後にドロワー並び順も即反映）。ウィジェット配置（IDは端末固有）と最近使ったアプリは除外
- 自動アップデート: 起動/復帰時に GitHub Releases を確認（6時間クールダウン付きでレート制限保護）、新バージョンがあればホームメニュー上部に「vX に更新する」表示 → タップで一時ファイル経由のアトミックダウンロード→インストーラ起動。設定画面から手動で確認・更新も可能
- HOMEボタン再押下でドロワー・検索・全ダイアログ/メニュー/フォルダをリセット
- ダイアログ類は共通のダークカードUI（`ScrimDialog`、アニメーション付き）

## 権限

| 権限 | 用途 |
|---|---|
| INTERNET | GitHub Releases API の更新チェックと APK ダウンロードのみ |
| REQUEST_INSTALL_PACKAGES | ダウンロードした更新APKのインストール |
| REQUEST_DELETE_PACKAGES | アンインストール確認画面（ACTION_DELETE）を開くため（Android 11+で必須） |
| BIND_APPWIDGET | ウィジェットホスト（AppWidgetHost） |
| EXPAND_STATUS_BAR | ホームのスワイプダウンで通知シェードを下ろすため |
| INSTALL_SHORTCUT（レガシー） | レガシー方式のショートカット追加ブロードキャストを受信しホームへピン留めするため（`LegacyShortcutReceiver`） |
| アクセシビリティサービス（任意） | 余白ダブルタップで画面オフ（`ScreenLockService`）。設定画面から有効化 |

広告SDK・解析SDK・位置情報・連絡先などへのアクセスは無し。
- `AndroidManifest.xml` の `<queries>` に MAIN/LAUNCHER と APPWIDGET_UPDATE を宣言
- `AppAdmin` の特権コマンド実行（アプリ無効化/有効化・一括アンインストール）は Play プロテクト誤検知対策のため現在無効化中。アプリの非表示/表示戻しは従来どおり動作

## 構成（全59ファイル・約500行目安の責務分離）

純粋ロジック・状態・UIレイヤーを責務別に分離している。

- **エントリ・ルート状態**: `MainActivity.kt`, `LauncherUi.kt`, `LauncherModels.kt`, `LauncherState.kt`, `LauncherWidgetBinder.kt`, `LauncherDialogs.kt`, `PinShortcutActivity.kt`, `LegacyShortcutReceiver.kt`
- **ホーム画面・グリッド**: `HomeClock.kt`, `HomeContent.kt`, `HomeFloatingControls.kt`, `HomeGrid.kt`, `HomeGridMath.kt`, `HomeGridPlacement.kt`, `HomeGridItemLayer.kt`, `HomeGridWidgetLayer.kt`, `HomeGridWidgetState.kt`, `HomeGridPendingWidget.kt`, `HomeGridGestures.kt`, `HomeGridEffects.kt`, `HomeGridOverlays.kt`, `Overview.kt`
- **ドック・ドロワー・セル**: `Dock.kt`, `DockStore.kt`, `DrawerUi.kt`, `DrawerSupport.kt`, `LauncherDrawerLayer.kt`, `LauncherGrid.kt`, `AppCells.kt`
- **ウィジェット**: `WidgetHostManager.kt`, `WidgetComponents.kt`, `WidgetGridMath.kt`, `WidgetPreview.kt`, `WidgetPickerDialog.kt`
- **ダイアログ・設定**: `ScrimDialog.kt`, `DialogComponents.kt`, `HomeMenu.kt`, `SettingsDialog.kt`, `HiddenAppsDialog.kt`, `LauncherFolderDialogs.kt`
- **永続化・ユーティリティ**: `SettingsStore.kt`, `SettingsStoreDock.kt`, `HomeLayoutStore.kt`, `Favorites.kt`, `Folders.kt`, `RecentStore.kt`, `DrawerOrderStore.kt`, `ItemCustomStore.kt`, `PinnedShortcuts.kt`, `AppRepository.kt`, `AppAdmin.kt`, `AppVisibility.kt`, `SearchUtil.kt`, `BackupManager.kt`, `UpdateChecker.kt`, `CrashLogger.kt`, `PermissionChecker.kt`, `ScreenLockService.kt`, `ShortcutsHelper.kt`
- **JUnit 4 単体テスト (`app/src/test/`)**: 全19スイート（`AppAdminTest.kt`, `DockMathTest.kt`, `DrawerButtonPosTest.kt`, `DrawerOrderTest.kt`, `FolderLinkTest.kt`, `FoldersTest.kt`, `HomeGridMathTest.kt`, `HomeGridPlacementTest.kt`, `HomeLayoutStoreTest.kt`, `ItemCustomStoreTest.kt`, `OverviewMathTest.kt`, `PermissionCheckerTest.kt`, `PinnedShortcutStoreTest.kt`, `SearchUtilTest.kt`, `SettingsStoreTest.kt`, `StoreSanitizeTest.kt`, `UpdateCheckerTest.kt`, `WidgetHostManagerTest.kt`, `WidgetPreviewTest.kt`）

## ビルド・テスト

JDK/Android SDK は不要。Docker の `ghcr.io/cirruslabs/android-sdk:36` に gradle 8.11.1 をマウントして使う。`keystore.properties` と `.keystore/ethereal.jks` がプロジェクト直下にある場合、debug/release とも同じ鍵で署名する（両方 `.gitignore` 済み）。

```bash
# 初回: gradle 8.11.1 を ~/.cache/gradle-dist へ取得
mkdir -p ~/.cache/gradle-dist && cd ~/.cache/gradle-dist
curl -sSL -o gradle-8.11.1-bin.zip https://services.gradle.org/distributions/gradle-8.11.1-bin.zip
unzip -q gradle-8.11.1-bin.zip

cd /path/to/ethereal
# JUnit 単体テスト + Debug APK
docker run --rm -v "$PWD":/proj   -v ~/.cache/gradle-dist:/gdist -v ~/.gradle-android:/root/.gradle -w /proj   ghcr.io/cirruslabs/android-sdk:36   /gdist/gradle-8.11.1/bin/gradle :app:testDebugUnitTest :app:assembleDebug --console=plain
# 配布用: :app:assembleRelease（R8 で約4分、app-release.apk）
```

## 実機インストール

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
# 既定ランチャー設定後、ウィジェットのbindが弾かれる環境（MIUI等）では:
adb shell appwidget grantbind --package jp.kirin.ethereal --user 0
```

## 既知の制約

- 配布APKは release 署名 + R8/リソース圧縮（v0.10.0〜）。APKは約2.9MB
- v0.9.0以前は毎回異なる debug 鍵で署名されていたため、v0.10.0 は上書きインストール不可（一度アンインストールが必要）。v0.10.0 以降は固定鍵なので上書き更新できる
- ウィジェット配置とウィジェットIDはバックアップ対象外（AppWidgetHost の ID は端末固有のため）。バックアップ復元後はウィジェットを手で追加し直す
- ウィジェットのピッカーは同名アプリを1グループに統合表示するため、同名で別パッケージのウィジェットはパッケージ名の添字で見分ける
- ドロワーの名前順は NFKC＋カナ→ひらがな正規化のみ。漢字で始まるアプリ名は「他」グループになる
- ドロワー最上段の「最近使ったアプリ」行は名前順ソートの対象外（使用順）
- `AppAdmin` の特権コマンド実行（アプリ無効化/有効化・一括アンインストール）は Play プロテクト誤検知対策のため現在無効化中
- MIUI でサードパーティランチャーを既定にすると、タスクキューの長押しメニューが効かなくなる（OS側の既知挙動）