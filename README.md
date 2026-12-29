# Joyride Safe (비공식)

[fundotinc/joyride](https://github.com/fundotinc/joyride) (MIT)에 안전장치를 더한 개인용 수정판입니다. OpenAI, fun.inc와 무관합니다.

- 직접 고른 앱과 홈 화면만 AI에게 보입니다. 금융·결제·인증·설정 앱은 고를 수 없습니다.
- 결제, 전송, 삭제, 동의 같은 버튼과 전송용 엔터는 AI가 누를 수 없습니다.
- 비밀번호, 인증번호, 카드번호 입력칸에서는 화면 공유가 멈춥니다.
- 기본 10분(최대 30분) 뒤 종료하고, 차단이 5번 이어져도 종료합니다.
- AI가 한 행동은 휴대폰 안에만 기록합니다. 입력한 글자는 기록하지 않습니다.

한계: 앱이 바뀌는 순간의 화면, 팝업 알림, 이름 없는 버튼은 놓칠 수 있습니다. 화면을 숨겨도 마이크는 계속 켜져 있습니다.

아래는 원본 설명입니다. 세션 시간 등 일부는 이 수정판과 다릅니다.

---

# <img src="docs/icon.svg" width="40" height="40" align="absmiddle" alt=""> Joyride

An experimental port of OpenAI's Skydive to Android. **[Install Here](https://github.com/fundotinc/joyride/releases/latest)**

Joyride requires access to OpenAI’s Skydive, which is currently available to **ChatGPT Pro** users in supported regions outside the EU, Switzerland and the UK. See the [OpenAI announcement](https://openai.com/index/meet-skydive/) for full eligibility criteria.

The same APK works on 32-bit and 64-bit ARM phones running **Android 13 or later**.

[![Discord](https://img.shields.io/discord/1544483755685585028?label=Discord&logo=discord&logoColor=white&color=5865F2)](https://discord.gg/qYBbGmwBhr)

https://github.com/user-attachments/assets/b813320c-8d24-4f45-96f4-c1636f3f0c61

[Install the latest APK](https://github.com/fundotinc/joyride/releases/latest)

## How to use

1. Unpack the Joyride package.
2. Sign in with ChatGPT.
3. Tap **Enable app access**, then turn on [**Joyride Controls**](docs/controls.jpg) in Android’s Accessibility settings.
4. Tap **Start**.

On Samsung Galaxy, go to **Accessibility → Installed apps → Joyride Controls** and turn on the top switch.

To launch from Quick Settings, open the **•••** menu, choose **Add to Quick Settings**, and confirm. Tap the Joyride tile to start a session. Joy starts on the app you were using instead of the home screen. When it shows **Active**, tap it again to stop sharing.

To add a home screen widget, open the **•••** menu and choose [**Add Widget to Home**](docs/widget.png). Tap Joy in the widget to start a session. The widget stays empty until the session ends and Joy returns.

During a session, Joyride keeps your screen awake and shares your screen and microphone audio with OpenAI. Tap **Stop** in Joyride to end sharing.

Choose **••• → Session limit** before starting to set the limit to 10, 30, or 60 minutes. The default is 60 minutes.

Choose **••• → Mute microphone** in Joyride while connecting or during a call. Screen sharing and remote control continue. Choose **Unmute microphone** in the same menu to speak again.

## Develop

Use JDK 21, Android SDK 37, Build Tools 37.0.0 or 36.0.0, and Node 24+. Set `JAVA_HOME` and `ANDROID_HOME`.

For a debug build, run `./gradlew assembleDebug` and install `app/build/outputs/apk/debug/app-debug.apk`.
Look for **Joyride Dev** and **Joyride Controls (Dev)** when testing alongside the release app.

```sh
./gradlew testDebugUnitTest lintRelease
node --test tests/*.test.mjs
./gradlew connectedDebugAndroidTest  # Set ANDROID_SERIAL first
```

The [device benchmark](docs/benchmark.md) runs locally without a ChatGPT account.

## Release

Bump `versionCode` and `versionName` in `app/build.gradle.kts`. Point `SKYDROID_KEY_DIR` (default `~/.local/share/skydroid`) at the original `release.p12` (alias `skydroid`) and its one-line `password` file.

Run `./scripts/release.sh` to test, sign, and verify. Attach `joyride.apk` and `joyride.apk.sha256` from `app/build/outputs/apk/release/` to a private GitHub Release.

---

[MIT License](LICENSE). Made by [fun.inc](https://fun.inc/). Not affiliated with OpenAI.
