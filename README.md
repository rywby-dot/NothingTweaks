<p align="center">
  <img src="logo.png" alt="Logo" height="70" valign="middle" />
  <img src="title_animated.svg" alt="Nothing Tweaks" height="80" valign="middle" />
</p>

<br>

> **NothingTweaks_Fork — an Xposed module designed to customize and enhance the Nothing OS experience.**

Maintained by **[rywby](https://github.com/rywby-dot)**, this fork of **[NothingTweaks by RevealedSoulEven](https://github.com/RevealedSoulEven/NothingTweaks)** adds more customization, charging controls, and a Material 3 settings interface while retaining the original module’s features.

> **🌟 Now Supports Nothing OS 5.0**


## ✨ Features

NothingTweaks_Fork comes packed with a variety of modifications to elevate your Nothing OS experience. _Click any section below to expand and view the available tweaks._

### 🎨 Interface

<details>
<summary><b>Material Colors</b></summary>
<br>

| Feature | Description |
| :--- | :--- |
| **Custom System Palette** | Replace the selected system Material palette with a generated custom palette, including colors exposed by Android to apps that follow the system theme. |
| **Single Color Mode** | Generate the palette from one #RRGGBB seed color, or leave it empty to use the color selected in system settings. |
| **Individual Color Families** | Optionally set Primary, Secondary, Tertiary, Neutral, and Neutral Variant independently. Unspecified families are generated automatically; each input defines a tonal family rather than a fixed color for every element. |
| **System AMOLED Modes** | Choose black backgrounds while retaining tonal surfaces, or make palette-based backgrounds and surfaces black, including cards. Apps with their own colors may look different. |
| **Home Screen Colors** | Set separate #RRGGBB background colors for themed home screen icons, folders, and supported Nothing or system-palette widgets. Leave fields empty to restore system colors. |

</details>

<details>
<summary><b>Status Bar</b></summary>
<br>

| Feature | Description |
| :--- | :--- |
| **Status Bar Brightness Slider** | Slide horizontally across the status bar to smoothly adjust screen brightness. |
| **Double Tap to Sleep** | Double tap the status bar to turn off the screen. |
| **Status Bar Edge Padding** | Adjust left and right edge spacing of the status bar content to match your display corners. |
| **Notification Icon Limit** | Set the maximum number of notification icons shown in the status bar and AOD. |
| **Nothing Earphone Icon** | Replaces the generic Bluetooth status bar icon with the official Nothing earbud glyph whenever any Bluetooth audio device is connected. |
| **Hide More Status Bar Icons** | Select additional status bar icons to hide in real time, including the clock, silent mode, network type, SIM indicators, and alarm. |
| **Show Seconds** | Displays real-time seconds in the status bar clock. |
| **Show Day of Week** | Prepends the abbreviated weekday (e.g. `Mon 10:10`) to the status bar clock. |
| **Custom Text** | Appends custom text after the status bar time (up to 24 characters). |
| **Network Speed Indicator** | Display real-time upload and download speeds directly in the status bar. |
| **Indicator Position** | Choose placement next to the Clock (Left) or next to Battery &amp; System Icons (Right). |
| **Display Mode** | Switch between combined total speed (e.g. `1.2 MB/s`) or separate upload and download rates (e.g. `▲ 20K ▼ 1.2M`). |
| **Auto-hide When Inactive** | Automatically hides the indicator when network is idle (&lt; 1 KB/s) to keep the status bar uncluttered. |
| **Show Activity Arrows** | Display sleek `▲` and `▼` directional arrows instead of text labels (Separate mode only). |
| **White Status Bar Opacity** | Adjust the opacity of status bar content in its white appearance from 0% to 100%; the dark appearance keeps its normal opacity. |

</details>

<details>
<summary><b>Navigation</b></summary>
<br>

| Feature | Description |
| :--- | :--- |
| **Back Gesture Hold to Kill App** | Hold the back gesture or back button and release to immediately kill and force-stop the foreground application. |
| **Hide Keyboard Space** | Removes the bottom keyboard area containing the hide-keyboard arrow and input-method switcher while typing. |
| **Hide Nav Bar (with Circle to Search)** | Hides the navigation bar gesture pill completely while preserving all gesture navigation and Circle to Search functionality. |

</details>

<details>
<summary><b>Lockscreen</b></summary>
<br>

| Feature | Description |
| :--- | :--- |
| **Double Tap to Sleep** | Double tap any empty area on the lockscreen to immediately turn off the screen. |
| **Double Tap to Wake** | Double tap the screen while screen is off or in AOD to wake the device. |
| **Additional Charging Info** | Displays real-time wattage (W), current (mA), voltage (V), and battery temperature (°C) while charging. Positioned 10dp above the fingerprint/lock icon. |
| **Scramble PIN** | Randomizes the positions of the PIN keypad digits on every unlock attempt. |
| **Skip Power-Off Verification** | Allows powering off or restarting the device from the lock screen without entering your PIN/password. |
| **Hide Clock** | Hides the stock lockscreen clock and widgets (smartspace), ideal for third-party depth effect wallpapers. |
| **Remove Glimpse Ads** | Disables the sponsored Glance / Glimpse magazine wallpaper on the lock screen. |
| **Screen-Off Gesture Guard** | Prevent lockscreen gestures and tap-to-wake during the screen-off transition while keeping fingerprint unlock available. |

</details>

### 📱 Device

<details>
<summary><b>Battery &amp; Charging</b></summary>
<br>

| Feature | Description |
| :--- | :--- |
| **Charging Limit** | Automatically pauses charging when the battery reaches your chosen percentage to prevent cell degradation and prolong overall battery lifespan. |
| **Stop Charging At (Limit Slider)** | Choose a limit from 1% to 100% in 1% steps. Charging resumes 2 percentage points below the limit in continuous mode, or below the limit in scheduled mode. |
| **Charging Paused Notification** | Displays a status notification whenever charging is paused at the set limit. |
| **Why Cap at 80% Guide** | Built-in expandable explanation of how charge limits can reduce battery wear. |
| **Daily Charging Schedule** | Apply the charge limit only within a custom daily time range, including overnight ranges. Outside it, charging returns to Nothing OS control and respects its configured limit. Disable stock Smart Charging when using this schedule. |
| **Release Before Alarm** | Resume normal charging a configurable number of minutes before the next alarm. The scheduled limit stays off until the current range ends. |
| **Silent Schedule Notification** | Show a silent notification while plugged in during an active range. Expand it to disable the range just for this occurrence. |
| **Reverse Wireless Charging Limit** | Replace the stock battery cutoff with a custom threshold from 1% to 99%, or select 0 to disable the percentage cutoff. Enable reverse charging through the usual system controls; disabling the override restores the previous system threshold. |

</details>

<details>
<summary><b>Fingerprint</b></summary>
<br>

| Feature | Description |
| :--- | :--- |
| **Colour the Scanning Dots** | Re-colors the animated scanning ripple dots around your finger during biometric authentication. |
| **Random Colour Every Tap** | Automatically rolls a fresh, vibrant color every time you touch the fingerprint scanner. |
| **Custom Colour Picker** | Choose a static color with transparency using #AARRGGBB (when random mode is off). |
| **Hide Screen-Off Fingerprint Icon** | Skip the brief fingerprint icon display immediately after turning off the screen while preserving AOD and fingerprint unlock. |

</details>

<details>
<summary><b>Device Features</b></summary>
<br>

| Feature | Description |
| :--- | :--- |
| **Palm Touch Sleep** | Turn off the screen by covering the display with your palm on the lockscreen. |
| **Flip to Record** | Flip the phone face-down to automatically start voice recording. |
| **Super Volume Boost** | Enables a higher maximum audio volume ceiling. |
| **Stepless Volume** | Unlocks continuous, granular volume adjustment levels. |
| **Customize Volume Steps** | Customize the number of physical volume button steps for Media, Ring, and Alarm. |
| **Essential Key Remapping** | Remap single, double, triple, and long presses of the physical Essential Key to flashlight, sound mode cycling, screenshot, opening an app, doing nothing, or the system default. |
| **Advanced Power Menu** | Adds direct reboot options for Recovery and Bootloader / Fastboot to the power menu. |
| **Allow 180° Rotation** | Allows the screen to rotate completely upside-down (reverse portrait). |
| **Remap Power Button Double Tap** | Remap the double-tap power button gesture to open any app of your choice instead of opening the default camera. |

</details>

<details>
<summary><b>Screenshots &amp; Screen Recording</b></summary>
<br>

| Feature | Description |
| :--- | :--- |
| **Allow Screenshots &amp; Recording Everywhere** | Allows taking screenshots, screen recording, and casting in restricted apps and throughout the system, while blocking screenshot and recording detection. |
| **Screen Recorder Quality** | Force the built-in screen recorder to clamp at 720p or 1080p @ 60fps for smoother or lower-bandwidth recordings. |
| **Disable Screenshot Flash** | Disables the bright white screen flash animation when capturing screenshots. |
| **Screenshot Serial Number** | Optionally watermarks your device serial number (`SN: <serial>`) onto captured screenshots. |

</details>

<details>
<summary><b>AI &amp; Misc</b></summary>
<br>

| Feature | Description |
| :--- | :--- |
| **Both Volume Keys for Torch** | Press both volume buttons together when the screen is off to toggle the flashlight. |
| **Disable Safe Volume Warning** | Permanently disables the high-volume warning dialog and volume limit when increasing headphone volume. |
| **Gemini AI Clipboard Chip** | Redirects the Nothing OS clipboard AI action chip to Google Gemini instead of ChatGPT. |
| **Volume Panel Timeout** | Customize the duration (in milliseconds) before the volume slider automatically dismisses (default: 3000 ms). |
| **Disable Temperature Warnings** | Disables intrusive high-temperature system warning dialogs. |
| **Unlock Hidden Apps Directly** | Open the hidden apps drawer directly without prompting for fingerprint or passcode authentication. |
| **Non-monochrome Icons** | Pick apps that should keep their original colorful icons while every other app uses the monochrome icon theme. Includes a live preview and a "hide unnecessary" filter. |

</details>

<details>
<summary><b>App Settings</b></summary>
<br>

| Feature | Description |
| :--- | :--- |
| **Material 3 Interface** | Grouped settings, Material switches, sliders, color and time pickers, and native system predictive back navigation. No blur effects. |
| **Settings Search** | Search setting names and descriptions, then jump directly to the matching item. |
| **App Accent** | Use Monet system colors (enabled by default), or choose a custom accent. The default fixed accent is Nothing red. |
| **App AMOLED Background** | Use a pure black (#000000) background for the module’s own interface, independently of the system palette. |
| **About &amp; Credits** | View the app version, original project and fork credits, source code, and issue or feature request links. |

</details>

## 🚀 Installation

1. Ensure your device is rooted and an Xposed-compatible framework such as **[LSPosed](https://github.com/LSPosed/LSPosed)** or Vector is installed.
2. Download the NothingTweaks_Fork APK from this fork’s **[Releases](https://github.com/rywby-dot/NothingTweaks/releases)** page, or build it from source, and install it.
3. Open your **LSPosed / Vector manager**, enable **NothingTweaks_Fork**, and select its recommended scope. Keep Settings selected: reverse charging customization uses it even though system Settings integration has been removed.
4. Reboot your device to load the hooks in all scoped processes. Some later setting changes only need an app or SystemUI restart; follow the prompts in the module.
5. Open the **NothingTweaks_Fork** app to configure your settings!


## 🤝 Credits & Acknowledgements

This project would not have been possible without the amazing work of the Android modding community. Special thanks to:

* **[RevealedSoulEven](https://github.com/RevealedSoulEven)** - For the original [NothingTweaks](https://github.com/RevealedSoulEven/NothingTweaks) module.
* **[rywby](https://github.com/rywby-dot)** - For maintaining this fork and its additional features.
* **[rovo89](https://github.com/rovo89)** - For creating the original [Xposed Framework](https://github.com/rovo89/Xposed), which pioneered this level of Android customization.
* **[LSPosed Team](https://github.com/LSPosed/LSPosed)** - For maintaining and advancing the modern ART hooking framework that powers this module today.
* **[Rares6567](https://github.com/Rares6567)** - For _"hide space under keyboard"_ feature. And his project [NothingXpert](https://github.com/Rares6567/NothingXpert).
* **[LSPosed/DisableFlagSecure](https://github.com/LSPosed/DisableFlagSecure)** - For the logic and research behind bypassing screenshot / screen recording detection.

<br>

---
<sub>*Disclaimer: This module modifies system-level components. Use it at your own risk.*</sub>


## 🔀 Differences from the Original

* **Material 3 design** with native predictive back, grouped settings, and no blur.
* **App appearance settings**: Monet by default, custom accents, and an AMOLED background.
* **Settings search** with direct navigation to matching items.
* **Custom system Material colors**: one seed or up to five individually configured tonal families, plus AMOLED modes.
* **Separate home screen colors** for themed icon backgrounds, folders, and supported widgets.
* **White status bar opacity** control.
* **Custom reverse wireless charging cutoff**, including removal of the percentage limit.
* **More flexible charge limits**: 1–100% in 1% steps, daily time ranges, release before alarms, and a silent notification with a skip-once action.
* **Hide the brief screen-off fingerprint icon** while keeping AOD and fingerprint unlock.
* **Screen-off gesture guard** for unintended touch gestures during the locking animation.
* **Reworked Hide Keyboard Space** implementation.
* **Reorganized categories** matching the app; clock and network speed controls are under Status Bar, home colors under Material Colors, and system tweaks under Device Features.
* **Removed system Settings integration**; credits, app information, and fork issue links are available in App Settings.
