# How to Use LibBytebeat

This guide explains how to integrate LibBytebeat into an Android application or a Sketchware Pro project.

LibBytebeat generates audio from mathematical expressions and allows you to control each track using a unique ID.

## Table of Contents

- [Installation](#installation)
- [First Bytebeat](#first-bytebeat)
- [Custom Track IDs](#custom-track-ids)
- [Playback Controls](#playback-controls)
- [Volume](#volume)
- [Sample Rate](#sample-rate)
- [Output Modes](#output-modes)
- [Duration and Looping](#duration-and-looping)
- [Seeking](#seeking)
- [Changing Expressions](#changing-expressions)
- [Multiple Tracks](#multiple-tracks)
- [Track Information](#track-information)
- [Expression Validation](#expression-validation)
- [PCM Rendering](#pcm-rendering)
- [WAV Export](#wav-export)
- [Sketchware Pro Example](#sketchware-pro-example)
- [Error Handling](#error-handling)
- [Cleanup](#cleanup)
- [API Reference](#api-reference)

## Installation

Download the library from the repository's Releases section when available.

Import the `.aar` or `.jar` artifact into your Android project using the dependency management system supported by your development environment.

Add the following Java import:

```java
import libbytebeat.libbytebeat;
```

The library uses its own Java package. It does not require your application to use a specific package name.

## First Bytebeat

The simplest way to create and play a bytebeat is to register an expression and use the returned ID.

```java
String id = libbytebeat.BYTEBEAT(
    "t * (t >> 5 | t >> 8)"
);

libbytebeat.VOLUME(id, "50%");
libbytebeat.REPRODUCE(id);
```

LibBytebeat automatically generates an ID when you do not provide one.

To stop playback:

```java
libbytebeat.STOP(id);
```

If you need to control the track from another event or method, store the ID in a field accessible to those events.

## Custom Track IDs

You can assign your own ID to a bytebeat expression.

```java
libbytebeat.BYTEBEAT(
    "t * (t >> 5 | t >> 8)",
    "music1"
);

libbytebeat.REPRODUCE("music1");
```

The recommended argument order for `BYTEBEAT` is:

```java
libbytebeat.BYTEBEAT("expression", "id");
```

Alternatively, use `REGISTER` with the ID first:

```java
libbytebeat.REGISTER(
    "music1",
    "t * (t >> 5 | t >> 8)"
);
```

Use descriptive IDs when managing multiple tracks.

Examples:

- `music1`
- `background`
- `melody`
- `rhythm`
- `sound_effect`

## Playback Controls

### Play

```java
libbytebeat.REPRODUCE("music1");
```

You can also use:

```java
libbytebeat.PLAY("music1");
```

### Stop

```java
libbytebeat.STOP("music1");
```

### Pause

```java
libbytebeat.PAUSE("music1");
```

### Resume

```java
libbytebeat.RESUME("music1");
```

### Restart

```java
libbytebeat.RESTART("music1");
```

### Stop All Tracks

```java
libbytebeat.STOP_ALL();
```

### Pause All Tracks

```java
libbytebeat.PAUSE_ALL();
```

### Resume All Tracks

```java
libbytebeat.RESUME_ALL();
```

## Volume

### Individual Track Volume

Use `VOLUME` to change the volume of a specific track.

```java
libbytebeat.VOLUME("music1", "75%");
```

You can also use a numeric value between 0.0 and 1.0.

```java
libbytebeat.VOLUME("music1", 0.75);
```

### Master Volume

The master volume affects the library's overall playback volume.

```java
libbytebeat.MASTER_VOLUME("50%");
```

### Get Volume

```java
float volume = libbytebeat.GET_VOLUME("music1");

double masterVolume = libbytebeat.GET_MASTER_VOLUME();
```

Start with a low volume when testing new expressions.

## Sample Rate

The sample rate determines how many audio samples are generated per second.

### Set Sample Rate

```java
libbytebeat.SET_SAMPLERATE("music1", 8000);
```

You can also use a string:

```java
libbytebeat.SET_SAMPLERATE("music1", "8000");
```

### Get Sample Rate

```java
int sampleRate = libbytebeat.GET_SAMPLERATE("music1");
```

Changing the sample rate can change the speed and pitch of the resulting bytebeat.

## Output Modes

LibBytebeat supports the following sample interpretation modes:

| Mode | Description |
|------|-------------|
| `u8` | Unsigned 8-bit |
| `s8` | Signed 8-bit |
| `u16` | Unsigned 16-bit |
| `s16` | Signed 16-bit |

### Set Output Mode

```java
libbytebeat.SET_MODE("music1", "u8");
```

### Get Output Mode

```java
String mode = libbytebeat.GET_MODE("music1");
```

Different modes can produce different sounds from the same expression.

## Duration and Looping

### Set Duration

Duration is specified in seconds.

```java
libbytebeat.SET_LENGTH("music1", 30.0);
```

Alternatively:

```java
libbytebeat.SET_DURATION("music1", 30.0);
```

### Enable Looping

```java
libbytebeat.SET_LOOP("music1", true);
```

### Disable Looping

```java
libbytebeat.SET_LOOP("music1", false);
```

### Configure Loop Duration

```java
libbytebeat.SET_LOOP_SECONDS("music1", 15.0);
```

### Get Current Configuration

```java
double duration = libbytebeat.GET_LENGTH("music1");

boolean looping = libbytebeat.GET_LOOP("music1");
```

## Seeking

Use `SEEK` to change the playback position in seconds.

```java
libbytebeat.SEEK("music1", 10.0);
```

This example moves the playback position to 10 seconds.

The string overload is also available:

```java
libbytebeat.SEEK("music1", "10");
```

## Changing Expressions

You can replace the expression associated with an existing track ID.

```java
libbytebeat.SET_CODE(
    "music1",
    "(t & t >> 8) | (t * 3 & t >> 9)"
);
```

The alternative method `CODE` is also available:

```java
libbytebeat.CODE(
    "music1",
    "(t >> 4) & 255"
);
```

## Multiple Tracks

Each track can have its own ID, expression, volume, and playback configuration.

```java
libbytebeat.BYTEBEAT(
    "t * (t >> 5 | t >> 8)",
    "melody"
);

libbytebeat.BYTEBEAT(
    "(t & t >> 8) | (t * 3 & t >> 9)",
    "rhythm"
);

libbytebeat.VOLUME("melody", "40%");
libbytebeat.VOLUME("rhythm", "25%");

libbytebeat.REPRODUCE("melody");
libbytebeat.REPRODUCE("rhythm");
```

Stop only the rhythm:

```java
libbytebeat.STOP("rhythm");
```

The melody can continue playing independently.

## Track Information

### Check Playback Status

```java
boolean playing = libbytebeat.IS_PLAYING("music1");
```

### Get Track State

```java
String state = libbytebeat.STATE("music1");
```

### Get Track Information

```java
String information = libbytebeat.INFO("music1");
```

### List Registered IDs

```java
String[] ids = libbytebeat.LIST_IDS();
```

### Get Track Count

```java
int count = libbytebeat.COUNT();
```

### Get Track List

```java
String tracks = libbytebeat.LIST();
```

## Expression Validation

Validate an expression before registering it.

```java
String result = libbytebeat.VALIDATE(
    "t * (t >> 5 | t >> 8)"
);
```

You can also evaluate an expression at a specific sample position without starting playback.

```java
double value = libbytebeat.EVAL(
    "t * (t >> 5 | t >> 8)",
    1000
);
```

## PCM Rendering

Render a track into raw PCM audio data.

```java
byte[] pcm = libbytebeat.RENDER_PCM(
    "music1",
    10.0
);
```

The second argument specifies the duration in seconds.

Register the track before rendering it.

Raw PCM data does not include a WAV file header.

## WAV Export

### Render WAV Data

```java
byte[] wav = libbytebeat.RENDER_WAV(
    "music1",
    15.0
);
```

### Save a WAV File

```java
boolean success = libbytebeat.EXPORT_WAV(
    "music1",
    outputPath,
    15.0
);
```

You can also use:

```java
boolean success = libbytebeat.SAVE_WAV(
    "music1",
    outputPath,
    15.0
);
```

`outputPath` must contain a valid writable file path.

### Android Export Example

The following example saves a WAV file in the application's internal files directory.

```java
String outputPath = new java.io.File(
    getFilesDir(),
    "music1.wav"
).getAbsolutePath();

boolean success = libbytebeat.EXPORT_WAV(
    "music1",
    outputPath,
    15.0
);

if (success) {
    android.widget.Toast.makeText(
        this,
        "WAV exported successfully",
        android.widget.Toast.LENGTH_SHORT
    ).show();
} else {
    android.widget.Toast.makeText(
        this,
        libbytebeat.LAST_ERROR(),
        android.widget.Toast.LENGTH_LONG
    ).show();
}
```

Files stored in the application's internal directory are not automatically visible in the device's public music folder.

## Sketchware Pro Example

Create the following buttons in your project:

| View ID | Function |
|---------|----------|
| `button1` | Play |
| `button2` | Pause |
| `button3` | Resume |
| `button4` | Stop |
| `button5` | Restart |

Import the library and add the Java import:

```java
import libbytebeat.libbytebeat;
```

### Initialize Logic

Register the expression once when the player is initialized.

```java
libbytebeat.BYTEBEAT(
    "t * (t >> 5 | t >> 8)",
    "player"
);

libbytebeat.SET_SAMPLERATE("player", 8000);
libbytebeat.SET_MODE("player", "u8");
libbytebeat.VOLUME("player", "50%");
libbytebeat.SET_LOOP("player", true);
```

### Button 1 — Play

```java
libbytebeat.REPRODUCE("player");
```

### Button 2 — Pause

```java
libbytebeat.PAUSE("player");
```

### Button 3 — Resume

```java
libbytebeat.RESUME("player");
```

### Button 4 — Stop

```java
libbytebeat.STOP("player");
```

### Button 5 — Restart

```java
libbytebeat.RESTART("player");
```

### Volume SeekBar

For a SeekBar with a range from 0 to 100, use the following code in its progress change event.

```java
libbytebeat.VOLUME(
    "player",
    progress / 100.0
);
```

Replace `progress` with the actual progress variable provided by your event.

### Expression Editor

If your application includes an EditText named `edittext1`, you can update the expression using:

```java
String expression = edittext1.getText().toString();

boolean updated = libbytebeat.SET_CODE(
    "player",
    expression
);

if (!updated) {
    android.widget.Toast.makeText(
        this,
        libbytebeat.LAST_ERROR(),
        android.widget.Toast.LENGTH_LONG
    ).show();
}
```

## Error Handling

Some API methods return a boolean indicating whether the operation succeeded.

```java
boolean success = libbytebeat.REPRODUCE("music1");

if (!success) {
    String error = libbytebeat.LAST_ERROR();

    android.util.Log.e("LibBytebeat", error);
}
```

### Get the Last Error

```java
String error = libbytebeat.LAST_ERROR();
```

### Clear the Last Error

```java
libbytebeat.CLEAR_ERROR();
```

### Common Problems

**Track does not play**

- Verify that the track was registered.
- Check that the ID matches.
- Check individual and master volume.
- Check the expression for syntax errors.
- Check the device's audio output.

**Expression fails to compile**

- Check parentheses.
- Check supported operators and functions.
- Make sure the expression uses valid syntax.
- Inspect `LAST_ERROR()`.

**Audio continues after leaving the player**

Stop the track when the application no longer needs it.

```java
libbytebeat.STOP("player");
```

## Cleanup

### Remove a Track

```java
libbytebeat.REMOVE("music1");
```

### Remove All Tracks

```java
libbytebeat.REMOVE_ALL();
```

If your application owns all registered tracks and no longer needs them:

```java
libbytebeat.STOP_ALL();
libbytebeat.REMOVE_ALL();
```

Do not remove all tracks if other parts of your application still use them.

## API Reference

### Registration

| Method | Purpose |
|--------|---------|
| `BYTEBEAT(code)` | Register with an automatic ID |
| `BYTEBEAT(code, id)` | Register with a custom ID |
| `REGISTER(id, code)` | Register with the ID first |
| `REGISTER(code)` | Register with an automatic ID |
| `REMOVE(id)` | Remove a track |
| `REMOVE_ALL()` | Remove all tracks |
| `SET_CODE(id, code)` | Replace an expression |
| `CODE(id, code)` | Alternative expression setter |

### Playback

| Method | Purpose |
|--------|---------|
| `REPRODUCE(id)` | Play a track |
| `PLAY(id)` | Alternative play command |
| `PAUSE(id)` | Pause a track |
| `RESUME(id)` | Resume a track |
| `STOP(id)` | Stop a track |
| `RESTART(id)` | Restart a track |
| `SEEK(id, seconds)` | Change playback position |
| `STOP_ALL()` | Stop all tracks |
| `PAUSE_ALL()` | Pause all tracks |
| `RESUME_ALL()` | Resume all tracks |

### Configuration

| Method | Purpose |
|--------|---------|
| `VOLUME(id, volume)` | Set track volume |
| `GET_VOLUME(id)` | Get track volume |
| `MASTER_VOLUME(volume)` | Set global volume |
| `GET_MASTER_VOLUME()` | Get global volume |
| `SET_SAMPLERATE(id, rate)` | Set sample rate |
| `GET_SAMPLERATE(id)` | Get sample rate |
| `SET_MODE(id, mode)` | Set output mode |
| `GET_MODE(id)` | Get output mode |
| `SET_LENGTH(id, seconds)` | Set duration |
| `GET_LENGTH(id)` | Get duration |
| `SET_LOOP(id, enabled)` | Enable or disable looping |
| `GET_LOOP(id)` | Get loop status |
| `SET_LOOP_SECONDS(id, seconds)` | Configure loop duration |

### Rendering

| Method | Purpose |
|--------|---------|
| `RENDER_PCM(id, seconds)` | Render raw PCM data |
| `RENDER_WAV(id, seconds)` | Render WAV data |
| `EXPORT_WAV(id, path, seconds)` | Export a WAV file |
| `SAVE_WAV(id, path, seconds)` | Save a WAV file |

### Information and Diagnostics

| Method | Purpose |
|--------|---------|
| `IS_PLAYING(id)` | Check playback status |
| `STATE(id)` | Get track state |
| `INFO(id)` | Get track information |
| `LIST_IDS()` | Get registered IDs |
| `LIST()` | Get track list |
| `COUNT()` | Get track count |
| `VALIDATE(code)` | Validate an expression |
| `EVAL(code, t)` | Evaluate an expression |
| `LAST_ERROR()` | Get the last error |
| `CLEAR_ERROR()` | Clear the last error |

## Example Expressions

### Classic

```text
t * (t >> 5 | t >> 8)
```

### Rhythmic

```text
(t & t >> 8) | (t * 3 & t >> 9)
```

### Complex

```text
(t & t >> 8) | (t * 3 & t >> 9) | (t >> 4 & t >> 12) | ((t * 5) & t >> 5)
```

### Simple Waveform

```text
(t >> 4) & 255
```

## Additional Resources

- [Project Repository](https://github.com/Azul991354/libbytebeat)
- [Releases](https://github.com/Azul991354/libbytebeat/releases)
- [Issue Tracker](https://github.com/Azul991354/libbytebeat/issues)
- [README](README.md)
- [Code of Conduct](CODE-OF-CONDUCT.md)

---

LibBytebeat is created and maintained by [Azul991354](https://github.com/Azul991354).
