---
name: deepseek-send-message
description: Send a chat message in the DeepSeek Android app (com.deepseek.chat) using only adb — clean text input plus send, verified streaming.
allowed-tools: Bash, PowerShell, Read
---

# Send a DeepSeek Chat Message via ADB

Reliably put known text into DeepSeek's input field and send it, triggering a
streaming response. No ADBKeyBoard or alternate IME required.

## Device facts

- **Device**: Boox N10ProIII, Android 14, e-ink. adb serial `9619026050001768`.
- **Screen**: 1860 x 2480.
- **App**: `com.deepseek.chat` / `.MainActivity` (DeepSeek 2.2.2).
- **Only IME installed**: `com.hanvon.inputmethod.hanvonime.pad/.HanvonIME`
  (Chinese Hanvon IME — the default). No Latin IME exists.
- **Send button**: clickable CONTAINER at `bounds=[1650,2297][1818,2465]`,
  center **(1734, 2381)**. The inner child has `content-desc="发送"` but
  reports `clickable="false"` — tap the OUTER container.

## Why this method (and not the obvious ones)

- `adb shell input text "..."` → Hanvon IME intercepts Latin letters as
  pinyin → garbage. **Unusable.**
- `adb shell input keyevent KEYCODE_ENTER` (66) → IME swallows it; inserts a
  newline, does NOT send. **Unusable.**
- `input tap 1734 2381` while the **keyboard is up** → the Hanvon candidate/
  prediction bar overlays the send button and intercepts the tap. **Flaky /
  fails silently.** The tap lands on the IME, not the app.
- **The fix**: dismiss the keyboard first (`KEYCODE_BACK`), then tap send.

## Clean text input — use the SEND intent (key trick)

DeepSeek's `.ShareProxyActivity` accepts `android.intent.action.SEND` with
`text/plain` and places the extra text **cleanly** into the EditText — no IME
interference, no pinyin mangling. This is the Android "share text" path.

The `am` command must be quoted so the device shell doesn't split the prompt
on spaces (which makes `am` parse the text as a package name):

```bash
PROMPT='Explain what a black hole is in one sentence.'
adb shell "am start -a android.intent.action.SEND -t text/plain \
  --es android.intent.extra.TEXT '$PROMPT' \
  -n com.deepseek.chat/.ShareProxyActivity"
```

PowerShell equivalent (use here-string or double-quote carefully — `$PROMPT`
must reach the device shell expanded by PowerShell but quoted for the device):

```powershell
$Prompt = 'Explain what a black hole is in one sentence.'
adb shell "am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT `"$Prompt`" -n com.deepseek.chat/.ShareProxyActivity"
```

## Full send sequence (copy-pasteable)

```bash
# 0. Your prompt (single-line works best; see Caveats for multi-line)
PROMPT='Explain what a black hole is in one sentence.'

# 1. Start DeepSeek fresh (clears any prior field state)
adb shell am force-stop com.deepseek.chat
sleep 2
adb shell am start -n com.deepseek.chat/.MainActivity
sleep 3

# 2. Put clean text into the input field via the SEND/share intent
adb shell "am start -a android.intent.action.SEND -t text/plain \
  --es android.intent.extra.TEXT '$PROMPT' \
  -n com.deepseek.chat/.ShareProxyActivity"
sleep 2

# 3. Dismiss the Hanvon keyboard so it can't intercept the send tap
adb shell input keyevent KEYCODE_BACK
sleep 1

# 4. Tap the send container (center of [1650,2297][1818,2465])
adb shell input tap 1734 2381

# 5. Verify streaming started (see below)
```

## Verify streaming started

Dump the UI and look for the stop button (`content-desc="停止"`) or growing
response text:

```bash
# Dump UI to a local file (use exec-out to avoid the Git Bash /sdcard path bug)
adb exec-out "uiautomator dump /dev/stdout" > /tmp/ui.xml 2>/dev/null

# Check for the STOP button (appears while the model is generating)
grep -o 'content-desc="停止"' /tmp/ui.xml

# Or check that response text is present (AI reasoning / answer text)
grep -oE 'text="[^"]+"' /tmp/ui.xml | grep -ivE '=""' | head -15
```

Streaming indicators (any one confirms success):
- `content-desc="停止"` (STOP button) — present while generating the answer.
- `text="正在思考"` / `text="已思考（用时 N 秒）"` — deep-thinking phase.
- `text="回答由 AI 生成，仅供参考"` — the AI-answer disclaimer banner.
- Response reasoning/answer text nodes that grow across repeated dumps.

Visual confirmation (e-ink screenshot):

```bash
adb exec-out screencap -p > /tmp/shot.png
# Then Read /tmp/shot.png to view
```

## One-time setup

**None required.** This method uses only built-in Android intents and `input`.
No ADBKeyBoard install, no IME change. The Hanvon IME stays as the default
throughout — nothing to restore.

### If you ever did install ADBKeyBoard (not needed, but for reference)

```bash
# Install
adb install ADBKeyBoard.apk
adb shell ime enable com.android.adbkeyboard/.AdbIME
adb shell ime set com.android.adbkeyboard/.AdbIME
# Send text: am broadcast -a ADB_INPUT_B64 --es msg <base64 of prompt>
# RESTORE Hanvon afterwards:
adb shell ime set com.hanvon.inputmethod.hanvonime.pad/.HanvonIME
```

## Caveats

- **Multi-line prompts**: the SEND intent handles single-line text cleanly. For
  prompts containing single quotes, escape them or use a different quoting
  strategy (e.g., base64-encode and decode on device, or write to a temp file
  and `am start` with the file URI). Newlines in the extra string become
  `&#10;` in the EditText and are preserved on send.
- **Keyboard must be dismissed before tapping send.** The Hanvon IME's
  candidate bar overlays the send button when the keyboard is up. Always run
  `adb shell input keyevent KEYCODE_BACK` and confirm
  `mInputShown=false` before the tap:
  ```bash
  adb shell dumpsys input_method | grep mInputShown   # expect false
  ```
- **Send-tap coordinate is stable at (1734, 2381)** on this device regardless
  of keyboard state (the Compose layout keeps the input bar pinned to the
  bottom). If a future DeepSeek version moves it, re-derive with:
  ```bash
  adb exec-out "uiautomator dump /dev/stdout" | grep -o '<node[^>]*content-desc="发送"[^>]*>'
  # then find the enclosing clickable="true" parent's bounds; tap its center.
  ```
- **`input tap` vs `input swipe`**: `input tap` works reliably once the
  keyboard is down. If a tap ever fails to register on the Compose send
  button, a zero-distance swipe is a fallback: `adb shell input swipe 1734 2381 1734 2381 50`.
- **Deep links `dpsk://` and `com.deepseek.chat://`** are registered by
  MainActivity but did not resolve via `am start -a VIEW -d dpsk://...` in
  testing (Android 14). No query-prefill deep link was found. Use the SEND
  intent instead.
- **Git Bash path bug**: never use `adb shell uiautomator dump /sdcard/x` then
  pull — Git Bash rewrites `/sdcard/x` to `C:/Program Files/Git/sdcard/x`.
  Always use `adb exec-out "uiautomator dump /dev/stdout"`.
