# Ethereal Launcher

自作のAndroid用ホームアプリ（ランチャー）。Kotlin + Jetpack Compose 製、広告なし・テレメトリなし。現在 v0.99.0。

## 特徴（現状）

### ホーム
- 壁紙を透かす透過ホーム。上部に時計（HH:mm / 40sp）と日付（長押しで非表示可）、検索バー
- **ページ式ホーム**: 横に最大5ページ。`PageSnapFlingBehavior` による fling 初速引き継ぎ1ページスナップ＋着地スプリング。各ページは左右 8dp 余白込みのサブグリッド（4分割／セル）単位で管理
  - ページ端までアイコン/ウィジェットをドラッグすると自動でページ送り（1ドラッグ1ページ）。最終ページの端では新しいページを自動作成
  - ページインジケータ（ドット）: 黒半透明ピル背景付き、タップで該当ページへ移動。ドラッグ中は `2 / 3` のページ番号ピルを表示
  - ホームメニューからページ追加・最後のページを削除（アイテム/ウィジェットが残っている場合は削除をガード）
- **縦横完全独立レイアウト＆PC高密度対応**: ホームの列数・行数（最大20x20）・ページ数・アイコン大きさ（7段階 `-2..4` / 最小22dp）・ドック・時計/検索表示・アイコン/ウィジェット配置は縦画面と横画面で完全に独立して保存
- ホームのアイコン/フォルダは長押しでつかんで指に自由追従、離した位置のグリッドへスプリング着地。ドロップ先が埋まっていれば同じページの一番近い空きマスへ
- ホームのアイコンを別のアイコンに重ねてドロップ→フォルダ作成、フォルダに重ねてドロップ→そのフォルダへ追加
- ゴミ箱へドラッグでホームから削除（ウィジェットは6秒以内 Undo で元の位置に復元）
- 余白ダブルタップで画面オフ（空ホームでも動作。アクセシビリティサービス `ScreenLockService` の許可が必要）
- 余白長押しでホームメニュー（設定 / ウィジェットを追加 / ホームにフォルダを作成 / ドックのアプリを選択 / 非表示のアプリを選択 / ページ追加・削除 / アイコン配置を整列し直す）
  - 「アイコン配置を整列し直す」は確認ダイアログ付きで「縦のみ/横のみ」または「縦横すべて」を選択可能
- ホーム上の2本指スワイプ: 下で通知シェード、上でドロワー
- ホームでピンチイン→メニュー（ウィジェット/アイコン配置のオーバービュー付き、空ページには「空」表示、サムネイルタップで移動）、ピンチアウトでメニューを閉じる

### ドック
- ホームの四辺に置けるドック（縦画面/横画面で位置・太さ・段数を独立設定: 下・上・左・右）
- 段数 1〜4、太さは自動または 56〜420dp（ドックの余白を長押しドラッグでルート座標基準の滑らかな太さ変更）
- ホームからアイコンをドックへドラッグして追加（ホバーでハイライト）。ドックから外へドラッグするとホームの離した位置へ着地
- ドック内は長押しドラッグで並び替え（多段ドックの上下段跨ぎ2D並び替え対応）
- スクロール追従（固定／ドックごと追従）を設定で切替

### ドロワー
- 右下ボタン / 検索バー / ヘッダー上スワイプ / 2本指上スワイプ / ダブルタップで開く（スワイプ系は設定「スワイプでドロワーを開く」でOFF可）。指に追従するインタラクティブ開き
- 検索欄フィルタ: NFKC正規化＋小文字化＋カタカナ→ひらがなで一致（「かめら」で「カメラ」、「ｇｏｏｇｌｅ」で「Google」）。空白区切りAND、前方一致→単語境界→部分一致の関連度順（`SearchUtil.rank`）を維持して表示。IME 検索キーで先頭候補を即起動。フォルダ名も対象
- 最近使ったアプリ行（最大12件、非表示アプリは自動除外、設定で表示切替）
- 名前順（五十音）ソート設定。右端に五十音/ABCインデックスバー（**タップ＆なぞりスクロール対応＋中央フローティング文字チップ表示**、濁点「ゔ」は「あ」行、数字・その他は「#/他」）。※漢字で始まるアプリは「他」に入る
- 長押しドラッグで並び替え、レイアウト編集（複数選択→フォルダ作成/非表示）
- **ドロワーのアプリを長押し→そのままホームへドラッグ**して配置（検索結果からそのままドラッグ配置にも対応、指追従ゴースト、離した位置に着地してドロワーを閉じる）

### フォルダ / アプリ管理
- フォルダ: 開いた画面で長押しドラッグ並び替え、**フォルダ内アプリアイコンの長押しメニュー**、編集・リネーム・削除。移動・削除で空になったフォルダは自動整理。ドロワー/ホームで別管理
- アイコン長押しで「アプリ情報」「アンインストール」「ホームに追加/外す」「ドックに追加/外す」「フォルダへ移動」「非表示にする」、アプリショートカット一覧（有効・rank順・最大6件）
- 非表示アプリ管理: 通常アプリの非表示、アプリの無効化/有効化・一括無効化、一括アンインストール（`su` / Magisk が必要、無効化一覧の読込は IO スレッド非同期）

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
  - ホーム列数・行数（縦横別）・ページ数、ドロワー列数、時計/検索バー/アプリ名（ホーム・ドロワー別）の表示、アイコンの大きさ7段階、ウィジェット余白、配置の細かさ、ドック（段数・太さ・位置・追従）、スワイプでドロワー、ドロワーを名前順、最近使ったアプリ行、ダブルタップで画面オフ、現在バージョン常時表示＆アップデート確認、バックアップ/復元
- バックアップ/復元（SAF、JSON、IO スレッド実行）: `app == "ethereal"` 検証付きで設定・ホーム配置・フォルダ・お気に入り・ドック・非表示アプリ・ドロワー順を保存・完全復元（復元直後にドロワー並び順も即反映）。ウィジェット配置（IDは端末固有）と最近使ったアプリは除外
- 自動アップデート: 起動時に GitHub Releases を確認（6時間クールダウン付きでレート制限保護）、新バージョンがあればホーム上部に通知 → 「更新する」で一時ファイル経由のアトミックダウンロード→インストーラ起動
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
| アクセシビリティサービス（任意） | 余白ダブルタップで画面オフ（`ScreenLockService`）。設定画面から有効化 |

広告SDK・解析SDK・位置情報・連絡先などへのアクセスは無し。
- `AndroidManifest.xml` の `<queries>` に MAIN/LAUNCHER と APPWIDGET_UPDATE を宣言
- 非表示アプリの無効化/有効化・一括アンインストールは `su`（Magisk 等）経由。権限が無い場合は失敗をトースト表示

## 構成（全46ファイル・全ファイル <=500行ルール）

アーキテクチャ規約は `AGENTS.md` に定義。純粋ロジック・状態・UIレイヤーを責務別に分離し、全ソースファイルを500行以下に維持している。

- **エントリ・ルート状態**: `MainActivity.kt`, `LauncherUi.kt`, `LauncherModels.kt`, `LauncherState.kt`, `LauncherWidgetBinder.kt`, `LauncherDialogs.kt`
- **ホーム画面・グリッド**: `HomeClock.kt`, `HomeContent.kt`, `HomeGrid.kt`, `HomeGridMath.kt`, `HomeGridPlacement.kt`, `HomeGridItemLayer.kt`, `HomeGridWidgetLayer.kt`, `HomeGridPendingWidget.kt`, `HomeGridGestures.kt`, `HomeGridEffects.kt`, `HomeGridOverlays.kt`, `Overview.kt`
- **ドック・ドロワー・セル**: `Dock.kt`, `DockStore.kt`, `DrawerUi.kt`, `LauncherGrid.kt`, `AppCells.kt`
- **ウィジェット**: `WidgetHostManager.kt`, `WidgetComponents.kt`, `WidgetPreview.kt`, `WidgetPickerDialog.kt`
- **ダイアログ・設定**: `ScrimDialog.kt`, `DialogComponents.kt`, `HomeMenu.kt`, `SettingsDialog.kt`, `HiddenAppsDialog.kt`
- **永続化・ユーティリティ**: `SettingsStore.kt`, `HomeLayoutStore.kt`, `Favorites.kt`, `Folders.kt`, `RecentStore.kt`, `DrawerOrderStore.kt`, `AppRepository.kt`, `AppAdmin.kt`, `AppVisibility.kt`, `SearchUtil.kt`, `BackupManager.kt`, `UpdateChecker.kt`, `ScreenLockService.kt`, `ShortcutsHelper.kt`
- **JUnit 4 単体テスト (`app/src/test/`)**: 全13スイート（`AppAdminTest.kt`, `DockMathTest.kt`, `DrawerOrderTest.kt`, `FoldersTest.kt`, `HomeGridMathTest.kt`, `HomeGridPlacementTest.kt`, `HomeLayoutStoreTest.kt`, `OverviewMathTest.kt`, `SearchUtilTest.kt`, `SettingsStoreTest.kt`, `StoreSanitizeTest.kt`, `UpdateCheckerTest.kt`, `WidgetHostManagerTest.kt`）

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

- 配布APKは release 署名 + R8/リソース圧縮（v0.10.0〜）。APKは約2.4MB
- v0.9.0以前は毎回異なる debug 鍵で署名されていたため、v0.10.0 は上書きインストール不可（一度アンインストールが必要）。v0.10.0 以降は固定鍵なので上書き更新できる
- ウィジェット配置とウィジェットIDはバックアップ対象外（AppWidgetHost の ID は端末固有のため）。バックアップ復元後はウィジェットを手で追加し直す
- ウィジェットのピッカーは同名アプリを1グループに統合表示するため、同名で別パッケージのウィジェットはパッケージ名の添字で見分ける
- ドロワーの名前順は NFKC＋カナ→ひらがな正規化のみ。漢字で始まるアプリ名は「他」グループになる
- ドロワー最上段の「最近使ったアプリ」行は名前順ソートの対象外（使用順）
- 非表示アプリの無効化／一括アンインストールは `su` が応答できる環境（Magisk 等）でのみ動作。Magisk の su 許可ダイアログに応答しないと拒否が記憶される
- MIUI でサードパーティランチャーを既定にすると、タスクキューの長押しメニューが効かなくなる（OS側の既知挙動）
