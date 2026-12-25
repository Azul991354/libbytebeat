# LibBytebeat

**An offline bytebeat synthesis library for Android and Sketchware Pro.**

LibBytebeat generates music and sound from mathematical expressions using a lightweight Java expression interpreter. It is designed for developers who want to add bytebeat synthesis to Android applications without bundling a JavaScript engine or architecture-specific native libraries.

Register an expression, assign it a track ID, and control playback directly from Java.

```java
libbytebeat.BYTEBEAT("t * (t >> 5 | t >> 8)", "demo");
libbytebeat.VOLUME("demo", "50%");
libbytebeat.REPRODUCE("demo");
```

## Table of Contents

- [Features](#features)
- [How Bytebeat Works](#how-bytebeat-works)
- [Requirements](#requirements)
- [Installation](#installation)
- [Quick Start](#quick-start)
- [Sketchware Pro Integration](#sketchware-pro-integration)
- [Playback Controls](#playback-controls)
- [Output Modes](#output-modes)
- [Expression Examples](#expression-examples)
- [API Reference](#api-reference)
- [PCM and WAV Export](#pcm-and-wav-export)
- [Project Structure](#project-structure)
- [Building From Source](#building-from-source)
- [Troubleshooting](#troubleshooting)
- [Contributing](#contributing)
- [Project Status](#project-status)
- [License](#license)
- [Credits](#credits)

## Features

- Real-time bytebeat synthesis.
- Offline expression evaluation and audio playback.
- Multiple tracks with independent IDs.
- Individual track volume and master volume.
- Pause, resume, stop, restart, and seek controls.
- Adjustable sample rate.
- Configurable track duration and looping.
- Signed and unsigned 8-bit and 16-bit output modes.
- Expression validation and evaluation.
- Raw PCM rendering and WAV export.
- Java implementation without Rhino.
- No architecture-specific `.so` libraries required.
- No dependency on a specific application package name.

## How Bytebeat Works

Bytebeat is a technique for generating sound from mathematical expressions. Instead of storing an audio recording, a program calculates sample values over time.

A simple expression is:

```text
t * (t >> 5 | t >> 8)
```

Here, `t` represents the sample position. As it increases, the expression produces a sequence of values that becomes an audio waveform.

Changing the expression, sample rate, or output mode can significantly change the resulting sound.

LibBytebeat evaluates expressions and converts their results into PCM audio for playback on Android.

## Requirements

### To use the library

- An Android application project.
- A development environment that supports importing Java libraries or Android AAR dependencies.
- An Android device or emulator for audio playback.

### To build the library

- Java Development Kit (JDK).
- Apache Maven.
- Android SDK.
- Android SDK Platform 35, or another installed platform configured through Maven.

## Installation

Download the library artifact from the [Releases page](https://github.com/Azul991354/libbytebeat/releases), if available.

| Format | Intended use |
|--------|--------------|
| `.aar` | Android projects that support Android library dependencies. |
| `.jar` | Projects that support importing Java libraries. |
| `-sources.jar` | Source code inspection and development. |

Import the main API class:

```java
import libbytebeat.libbytebeat;
```

The library uses its own Java package, `libbytebeat`. Your application's package name can be different.

## Quick Start

### Register and play a track

```java
String id = libbytebeat.BYTEBEAT(
    "t * (t >> 5 | t >> 8)"
);

libbytebeat.VOLUME(id, "50%");
libbytebeat.REPRODUCE(id);
```

### Register a track with a custom ID

Custom IDs make it easier to control tracks from different parts of your application.

```java
libbytebeat.BYTEBEAT(
    "t * (t >> 5 | t >> 8)",
    "music1"
);

libbytebeat.REPRODUCE("music1");
```

### Configure playback

```java
libbytebeat.SET_SAMPLERATE("music1", 8000);
libbytebeat.SET_MODE("music1", "u8");
libbytebeat.SET_LENGTH("music1", 30);
libbytebeat.SET_LOOP("music1", true);
libbytebeat.VOLUME("music1", "75%");
```

## Sketchware Pro Integration

LibBytebeat is designed to be usable from Sketchware Pro projects through Java imports and custom code.

### 1. Import the library

Import the compatible library artifact using the library management features available in your version of Sketchware Pro.

### 2. Add the Java import

```java
import libbytebeat.libbytebeat;
```

### 3. Create playback controls

For example, create buttons with the following IDs:

- `button_play`
- `button_pause`
- `button_resume`
- `button_stop`

### 4. Add code to the button events

**Play:**

```java
libbytebeat.BYTEBEAT(
    "t * (t >> 5 | t >> 8)",
    "player1"
);

libbytebeat.VOLUME("player1", "50%");
libbytebeat.REPRODUCE("player1");
```

**Pause:**

```java
libbytebeat.PAUSE("player1");
```

**Resume:**

```java
libbytebeat.RESUME("player1");
```

**Stop:**

```java
libbytebeat.STOP("player1");
```

### 5. Release tracks when leaving the player

If your application no longer needs the registered track, remove it:

```java
libbytebeat.REMOVE("player1");
```

For a player that owns all tracks, you can stop and remove them together:

```java
libbytebeat.STOP_ALL();
libbytebeat.REMOVE_ALL();
```

## Playback Controls

### Pause and resume

```java
libbytebeat.PAUSE("music1");
libbytebeat.RESUME("music1");
```

### Stop and restart

```java
libbytebeat.STOP("music1");
libbytebeat.RESTART("music1");
```

### Individual volume

```java
libbytebeat.VOLUME("music1", "75%");
```

### Master volume

```java
libbytebeat.MASTER_VOLUME("50%");
```

### Sample rate

```java
libbytebeat.SET_SAMPLERATE("music1", 8000);
```

### Looping

```java
libbytebeat.SET_LENGTH("music1", 30);
libbytebeat.SET_LOOP("music1", true);
```

### Replace an expression

```java
libbytebeat.SET_CODE(
    "music1",
    "(t & t >> 8) | (t * 3 & t >> 9)"
);
```

## Output Modes

| Mode | Description |
|------|-------------|
| `u8` | Unsigned 8-bit samples. |
| `s8` | Signed 8-bit samples. |
| `u16` | Unsigned 16-bit samples. |
| `s16` | Signed 16-bit samples. |

Example:

```java
libbytebeat.SET_MODE("music1", "s8");
```

The selected mode determines how expression results are interpreted before conversion to playback PCM.

## Expression Examples

These expressions can be used as starting points for testing and experimentation.

### Classic Bytebeat

```text
t * (t >> 5 | t >> 8)
```

### Rhythmic Pattern

```text
(t & t >> 8) | (t * 3 & t >> 9)
```

### Complex Pattern

```text
(t & t >> 8) | (t * 3 & t >> 9) | (t >> 4 & t >> 12) | ((t * 5) & t >> 5)
```

### Simple Oscillation

```text
(t >> 4) & 255
```

### Test an Expression in Java

```java
libbytebeat.BYTEBEAT(
    "(t & t >> 8) | (t * 3 & t >> 9)",
    "rhythm"
);

libbytebeat.SET_SAMPLERATE("rhythm", 8000);
libbytebeat.VOLUME("rhythm", "40%");
libbytebeat.REPRODUCE("rhythm");
```

Start at a low volume when experimenting with unfamiliar expressions.

## API Reference

The main public API is available through the `libbytebeat` class.

### Track Management

| Method | Description |
|--------|-------------|
| `BYTEBEAT` | Registers a bytebeat expression. |
| `REGISTER` | Registers an expression with an optional ID. |
| `SET_CODE` | Replaces the expression associated with a track. |
| `REMOVE` | Removes a registered track. |
| `REMOVE_ALL` | Removes all registered tracks. |

### Playback

| Method | Description |
|--------|-------------|
| `REPRODUCE` | Starts playback. |
| `PLAY` | Alternative playback method. |
| `PAUSE` | Pauses a track. |
| `RESUME` | Resumes a paused track. |
| `STOP` | Stops a track. |
| `STOP_ALL` | Stops all tracks. |
| `RESTART` | Restarts a track. |
| `SEEK` | Changes the playback position. |

### Audio Configuration

| Method | Description |
|--------|-------------|
| `VOLUME` | Sets individual track volume. |
| `MASTER_VOLUME` | Sets global volume. |
| `SET_SAMPLERATE` | Changes the sample rate. |
| `SET_MODE` | Selects the output sample mode. |
| `SET_LENGTH` | Configures track duration. |
| `SET_LOOP` | Enables or disables looping. |

### Track Information

| Method | Description |
|--------|-------------|
| `IS_PLAYING` | Checks whether a track is playing. |
| `STATE` | Returns the track state. |
| `INFO` | Returns information about a track. |

### Audio Rendering

| Method | Description |
|--------|-------------|
| `RENDER_PCM` | Renders raw PCM audio. |

Refer to the Java source files for exact method signatures, overloads, return types, and additional functionality.

## PCM and WAV Export

LibBytebeat includes components for rendering expressions into PCM data and working with WAV files.

This allows developers to build applications such as:

- Bytebeat players.
- Expression editors.
- Offline music generators.
- Audio preview tools.
- WAV exporters.
- Educational sound synthesis applications.

See `libbytebeat.java` and `Wav.java` for the rendering and export interfaces.

## Project Structure

```text
LibBytebeat/
├── pom.xml
├── README.md
├── CODE-OF-CONDUCT.md
├── consumer-rules.pro
└── src/
    └── main/
        ├── AndroidManifest.xml
        ├── aar-metadata.properties
        └── java/
            └── libbytebeat/
                ├── libbytebeat.java
                ├── LibBytebeat.java
                ├── Bytebeat.java
                ├── Engine.java
                ├── Expr.java
                ├── Track.java
                └── Wav.java
```

### Source Files

| File | Purpose |
|------|---------|
| `libbytebeat.java` | Main public API for registering and controlling tracks. |
| `LibBytebeat.java` | Alternative API entry point. |
| `Bytebeat.java` | Bytebeat API entry point. |
| `Engine.java` | Audio engine and track management. |
| `Expr.java` | Mathematical expression parsing and evaluation. |
| `Track.java` | Track playback, audio generation, and playback state. |
| `Wav.java` | WAV-related audio export functionality. |

## Building From Source

### 1. Clone the repository

```bash
git clone https://github.com/Azul991354/libbytebeat.git
cd libbytebeat
```

### 2. Check your build tools

```bash
java -version
mvn -version
```

### 3. Configure the Android SDK

Install Android SDK Platform 35 and set `ANDROID_HOME` to your SDK directory.

Example for Linux:

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
```

If your SDK is installed elsewhere, replace the path accordingly.

### 4. Build the project

```bash
mvn clean package
```

To select a different installed Android platform:

```bash
mvn clean package -Dandroid.platform=android-35
```

### 5. Locate the artifacts

The build output is placed in:

```text
target/
```

The Maven configuration is intended to produce a JAR, an AAR, and a sources JAR.

## Troubleshooting

### Maven cannot find `android.jar`

Check that the Android SDK is installed and that the configured platform exists.

```bash
echo "$ANDROID_HOME"
ls "$ANDROID_HOME/platforms"
```

If the SDK path is incorrect, update `ANDROID_HOME` before building.

### The application cannot resolve `libbytebeat`

Check that the library has been imported into the project and that the Java import is present:

```java
import libbytebeat.libbytebeat;
```

### A track does not play

Check the following:

- The expression is valid.
- The track was registered before playback.
- The same ID is used for registration and playback.
- The individual volume is not zero.
- The master volume is not zero.
- The device has an available audio output.

### The expression sounds different from another bytebeat player

Bytebeat implementations may interpret numeric values, bitwise operations, sample rates, and output modes differently.

Compare the sample rate and output mode first. If the difference remains, include the expression and expected behavior in a bug report.

### Audio is interrupted or distorted

Try a simpler expression and lower the volume. If multiple tracks are playing, test each track independently.

When reporting an audio issue, include your device model, Android version, expression, sample rate, and output mode.

## Contributing

Contributions are welcome.

Useful contributions include:

- Bug fixes.
- Expression interpreter improvements.
- Audio playback optimizations.
- Additional expression tests.
- Documentation improvements.
- Sketchware Pro integration examples.
- Testing across different Android versions and devices.

### Reporting a Bug

Open an issue with:

1. A description of the problem.
2. The library version.
3. The Android version and device model.
4. The expression that caused the issue.
5. Steps to reproduce the problem.
6. Relevant error messages or stack traces.

### Submitting Changes

1. Fork the repository.
2. Create a branch for your changes.
3. Implement and test your changes.
4. Commit with a descriptive message.
5. Open a pull request explaining what changed.

Read the [Code of Conduct](CODE-OF-CONDUCT.md) before participating.

## Project Status

LibBytebeat is under active development.

The public API, expression interpreter, audio engine, and packaging process may change as the project evolves. Test new releases before using them in production applications.

### Areas for Future Development

- Broader expression compatibility.
- Automated interpreter tests.
- Audio performance improvements.
- Additional integration examples.
- Device compatibility testing.
- Expanded API documentation.

These are development goals, not guarantees of future releases.

## License

Refer to the repository's `LICENSE` file for the applicable licensing terms, if one has been included.

## Credits

Created and maintained by [Azul991354](https://github.com/Azul991354).

Thanks to the developers and community members who experiment with bytebeat synthesis, report issues, and contribute improvements.

## Project Links

- [Repository](https://github.com/Azul991354/libbytebeat)
- [Releases](https://github.com/Azul991354/libbytebeat/releases)
- [Issue Tracker](https://github.com/Azul991354/libbytebeat/issues)
- [Code of Conduct](CODE-OF-CONDUCT.md)
