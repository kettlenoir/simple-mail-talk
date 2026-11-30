# SimpleMailTalk

決まった相手（AIエージェントのメールボックスなど）とメールでやり取りするための、チャット形式の軽量 Android メールクライアント。古い端末でも動くよう、WebView を使わず標準部品だけで作ってある（Android 8.0 以降対応）。

A chat-style, lightweight Android mail client for exchanging mail with one chosen correspondent (such as an AI agent mailbox). No WebView; framework widgets only, so it stays light on old 32-bit hardware.

## 仕組み

- 送信先は、設定画面で指定した1つのメールアドレスだけ。チャットの相手はこの宛先に限られる。
- 送信は自分のメールアカウントの SMTP、受信は IMAP。受信時は **From が宛先アドレスのメールだけ** をチャットの吹き出しとして取り込む。それ以外のメールには触れない。
- 返信はチャット画面に吹き出しで並ぶ。アプリを開いている間は90秒ごとに新着を確認する（バックグラウンド受信は v0.1 では未実装）。
- メールアカウントのパスワードは Android Keystore の鍵で暗号化して端末内に保存される（旧バージョンの平文保存は初回起動時に自動で移行）。サーバーへは SMTP/IMAP の認証にだけ使う。

## 検証ポイント（ソースで確認できること）

- 送信先は設定値（`to_address`）の1箇所だけで、他に送信先を組み立てるコードはない。
- ネットワーク接続先は、設定画面で入力した SMTP/IMAP サーバーだけ。解析送信や広告 SDK は入っていない。
- 依存ライブラリは Jakarta Mail (Android 版) のみで、ビルド時に Maven Central から取得する（jar はリポジトリに含めない）。

## ビルド

要件: JDK 17、Android SDK（platform android-34 / build-tools 34.0.0）。Gradle は使わない。

```sh
export ANDROID_HOME=/path/to/android-sdk
./build.sh   # -> simplemailtalk.apk
```

初回ビルド時に署名鍵（keystore/）が自動生成される。これは各自のローカル鍵で、リポジトリには含まれない。

## 使い方

1. APK をインストールする。
2. 初回起動で設定画面が開くので、宛先メールアドレスと、自分のメールアドレス・パスワード・送受信サーバーを入れる（Gmail / Outlook / Yahoo! Mail / iCloud のプリセットあり）。
   - Gmail のパスワードは通常のパスワードではなく「アプリパスワード」が必要。
   - プリセットにないメール会社は、送受信サーバーのホスト名とポートを手入力すれば使える。
3. チャット画面でメッセージを送ると、設定した宛先へメールが送られる。

## ライセンス

アプリ本体のコードは MIT License。Jakarta Mail は Eclipse Public License 2.0 / GPLv2 with Classpath Exception（jar は各自で Maven Central から取得）。
