# LibBytebeat --- HOW TO USE

**Complete usage guide**

This document explains how to integrate, configure, play, pause, resume,
stop, and troubleshoot LibBytebeat in an Android Java project.

LibBytebeat is a Java-based bytebeat audio library. It uses Android's
`AudioTrack` API for PCM playback and a custom expression parser written
in Java.

> Important: the expression parser is a small JavaScript-like expression
> interpreter, not a complete JavaScript engine. It does not execute
> arbitrary JavaScript programs. It supports only the syntax and
> functions implemented by `ExpressionParser.java`.

The guide assumes the library contains these source files:

``` text
src/main/java/libbytebeat/
├── libbytebeat.java
├── BytebeatPlayer.java
└── ExpressionParser.java
```

The Java package is `libbytebeat`. Java package names are
case-sensitive, so keep the folder name and `package` declaration
consistent.

# 1. What LibBytebeat does

LibBytebeat evaluates a mathematical or bitwise expression using a
sample counter named `t`. The result of that expression is converted
into a PCM audio sample and sent to Android's audio output.

A bytebeat expression commonly uses bitwise operations and the sample
counter. For example:

``` java
libbytebeat.BYTEBEAT(
    "demo",
    "(t * (t >> 5 | t >> 8))"
);
libbytebeat.INIT("demo");
```

The player repeatedly evaluates the expression while audio is playing.
`t` advances as samples are generated. The resulting waveform is heard
as sound.

The library is intended to be usable without architecture-specific `.so`
files. Java bytecode runs on Android devices supported by the app's
Android runtime. Audio output still depends on the device and Android
version.

# 2. Files and responsibilities

## `libbytebeat.java`

This is the public API. Application code should normally call this class
instead of creating `BytebeatPlayer` objects directly.

It stores player instances by ID, stores configuration values, validates
arguments, and exposes methods such as `BYTEBEAT`, `INIT`, `PAUSE`,
`RESUME`, `STOP`, and `STOPALL`.

## `BytebeatPlayer.java`

This class handles one audio player. It creates an `AudioTrack`,
generates PCM samples on a background thread, applies volume, and
manages playback state.

## `ExpressionParser.java`

This class parses and evaluates the supported expression syntax. It is
not a general-purpose JavaScript runtime and should not be treated as a
secure sandbox for untrusted scripts.

Do not rename these classes or move them to another package unless you
also update every import and reference that depends on their names.

# 3. Add the library to an Android project

Copy the `libbytebeat` directory into the Java source directory of the
Android module.

For a conventional Android project, the resulting path is:

``` text
app/src/main/java/libbytebeat/libbytebeat.java
app/src/main/java/libbytebeat/BytebeatPlayer.java
app/src/main/java/libbytebeat/ExpressionParser.java
```

If your project has a different source root, use the equivalent Java
source location. Do not place `.java` files in the assets directory;
Android does not compile Java source from assets.

At the top of all three files, verify that the package declaration is:

``` java
package libbytebeat;
```

The library uses Android classes such as `AudioTrack`, `AudioFormat`,
and `AudioManager`. It must be compiled as part of an Android
application or Android library module, not as a plain desktop Java
program.

No special Android permission is normally required for basic playback
through `AudioTrack`. The app should still follow Android lifecycle and
audio-focus practices appropriate to its use case.

# 4. Import and first playback

In a Java class, import the public API:

``` java
import libbytebeat.libbytebeat;
```

Create a player with a unique ID and an expression, then initialize it:

``` java
libbytebeat.BYTEBEAT(
    "first_sound",
    "(t * (t >> 5 | t >> 8))"
);

libbytebeat.INIT("first_sound");
```

`BYTEBEAT(id, expression)` creates or replaces the configured player.
`INIT(id)` starts playback for that ID.

Use an ID that describes the sound. IDs are strings and should be unique
among players that need to run independently.

If the ID does not exist when `INIT` is called, the API reports an
error. Always create the player before initializing it.

# 5. API quick reference

The public API described in this guide is:

  Method                       Purpose
  ---------------------------- -----------------------------------------------
  `BYTEBEAT(id, expression)`   Create or replace a player
  `HZ(id, value)`              Set sample rate
  `TYPE(id, value)`            Set output interpretation
  `VOLUME(id, value)`          Set volume from 0 to 100
  `INIT(id)`                   Start playback
  `PAUSE(id)`                  Pause playback
  `RESUME(id)`                 Resume paused playback
  `STOP(id)`                   Stop and remove a player
  `STOPALL()`                  Stop all players
  `ISPLAYING(id)`              Check whether it is playing
  `ISPAUSED(id)`               Check whether it is paused
  `CLEARCONFIG(id)`            Stop player and clear its saved configuration

The exact overloads available in your copy of `libbytebeat.java`
determine whether a value can be passed as an `int` or as a `String`.
The examples below use the overloads described by the library source.

# 6. Creating a player with BYTEBEAT

Use `BYTEBEAT` to create a player:

``` java
libbytebeat.BYTEBEAT("alarm", "t * (t >> 8)");
```

The first argument is the player ID. The second argument is the
expression text.

Calling `BYTEBEAT` again with the same ID replaces the previous player
in the implementation described here. Stop or replace players
deliberately; do not create a new player every frame or every UI update.

The expression is stored as text and evaluated by the custom parser
while samples are generated. Invalid syntax can cause evaluation to
fail, so test expressions before shipping them.

# 7. Setting the sample rate with HZ

Set the sample rate before starting the player:

``` java
libbytebeat.HZ("alarm", 22050);
libbytebeat.BYTEBEAT("alarm", "t * (t >> 8)");
libbytebeat.INIT("alarm");
```

The configured range in this implementation is 1,000 to 192,000 samples
per second. Common values include 8,000, 11,025, 22,050, 44,100, and
48,000.

A higher sample rate can improve high-frequency reproduction, but it
also increases the number of expression evaluations and audio samples
generated per second.

In the current player implementation, changing the sample rate while
playback is running is rejected. Stop and recreate the player if you
need to change it.

A sample rate is not the same as the frequency of a musical note. It is
the number of audio samples generated each second.

# 8. Choosing an output TYPE

The type determines how the numeric expression result is interpreted as
an audio sample.

Supported type names in the current API are:

  ---------------------------------------------------------------------
  Type                               Interpretation
  ---------------------------------- ----------------------------------
  `Bytebeat`                         Unsigned 8-bit style value,
                                     centered around zero

  `Signed_Bytebeat`                  Signed 8-bit style value

  `Floatbeat`                        Floating-point value clamped to
                                     the range -1.0 to 1.0

  `Funcbeat`                         Function-like expression text
                                     reduced to a simple return
                                     expression
  ---------------------------------------------------------------------

Example:

``` java
libbytebeat.TYPE("tone", "Floatbeat");
libbytebeat.BYTEBEAT("tone", "Math.sin(t * 0.05)");
libbytebeat.INIT("tone");
```

Type names are case-sensitive in the implementation. Use the exact
spelling shown in the table.

Set the type before playback. The current `BytebeatPlayer` rejects
changing its type while running.

# 9. Setting volume

Volume is configured as an integer from 0 through 100:

``` java
libbytebeat.VOLUME("tone", 60);
```

A value of `0` is silent. A value of `100` is the library's maximum
configured volume. Intermediate values scale the generated audio.

Example setup:

``` java
libbytebeat.BYTEBEAT("quiet", "t * (t >> 6)");
libbytebeat.VOLUME("quiet", 25);
libbytebeat.INIT("quiet");
```

The library's volume is separate from the device's media volume. The
final audible level depends on both the app's setting and the device
output level.

Do not use high volume to compensate for an expression that produces a
very small signal. First check the output type and expression range.

# 10. Starting, pausing, resuming, and stopping

Start a player with `INIT`:

``` java
libbytebeat.INIT("tone");
```

Pause without deleting the player:

``` java
libbytebeat.PAUSE("tone");
```

Resume a paused player:

``` java
libbytebeat.RESUME("tone");
```

Stop and remove the player:

``` java
libbytebeat.STOP("tone");
```

Stop every active player:

``` java
libbytebeat.STOPALL();
```

A stopped player is removed by the public API implementation described
here. To play it again, create it again with `BYTEBEAT`, apply
configuration, and call `INIT`.

Pause and stop are different. Pause is intended to preserve the player
for later resumption. Stop releases the audio resources and removes the
player.

# 11. Checking playback state

Use `ISPLAYING` to check whether a player is currently running:

``` java
boolean playing = libbytebeat.ISPLAYING("tone");
```

Use `ISPAUSED` to check whether it is paused:

``` java
boolean paused = libbytebeat.ISPAUSED("tone");
```

These methods return booleans. They are useful for updating a play/pause
button or preventing duplicate start actions.

Example:

``` java
if (libbytebeat.ISPLAYING("tone")) {
    libbytebeat.PAUSE("tone");
} else if (libbytebeat.ISPAUSED("tone")) {
    libbytebeat.RESUME("tone");
} else {
    libbytebeat.BYTEBEAT("tone", "t * (t >> 5)");
    libbytebeat.INIT("tone");
}
```

The example is intentionally simple. In a real app, keep your own UI
state synchronized with player lifecycle events and handle exceptions.

# 12. Clearing configuration

`CLEARCONFIG(id)` stops the player and removes its saved configuration:

``` java
libbytebeat.CLEARCONFIG("tone");
```

Use it when a sound is permanently removed from the app's current
session or when you want to return that ID to default settings.

After clearing, configure the player again before creating it. Do not
assume that old sample-rate, type, or volume settings remain available.

# 13. Expression syntax overview

Expressions are written as text. The parser recognizes the variable `t`,
numeric literals, parentheses, supported operators, constants, and
selected `Math` functions.

A minimal expression:

``` javascript
t
```

A bitwise expression:

``` javascript
(t * 5) & (t >> 7)
```

A mathematical expression:

``` javascript
Math.sin(t * 0.02) * 0.8
```

The expression language is deliberately limited. JavaScript syntax that
is not listed in this document should be assumed unsupported until
verified against the actual parser source.

# 14. The sample counter t

`t` is the sample counter. It starts at the beginning of playback and
advances as the player generates audio.

Bitwise bytebeat formulas often use shifts and multiplication of `t`:

``` javascript
(t * (t >> 8 | t >> 5)) 
```

Mathematical formulas can use `t` as a continuously increasing input:

``` javascript
Math.sin(t * 0.01)
```

The numerical scale of `t` depends on the sample rate and playback
duration. It is a sample index, not a time value in seconds.

To express a time-like value in seconds, a formula conceptually uses
`t / sampleRate`. The expression parser itself does not automatically
provide a variable named `sampleRate`.

# 15. Numeric literals and constants

The parser supports ordinary decimal numbers, hexadecimal numbers, and
scientific notation as implemented in the parser.

Examples:

``` javascript
123
0xFF
1.25
2.5e3
```

The constants `PI`, `E`, `Math.PI`, and `Math.E` are recognized by the
current parser.

Examples:

``` javascript
Math.sin(t * Math.PI / 180)
Math.pow(2, 3)
```

Do not assume support for binary literals, numeric separators, BigInt
suffixes, or every JavaScript numeric feature. Test those forms against
the parser before using them.

# 16. Operators

The parser includes arithmetic operators such as `+`, `-`, `*`, `/`,
`%`, and `**`.

It also includes bitwise operators such as `&`, `|`, `^`, `~`, `<<`,
`>>`, and `>>>`.

Comparison operators include `==`, `===`, `!=`, `!==`, `<`, `>`, `<=`,
and `>=`.

Logical operators include `&&`, `||`, and `!`. The ternary conditional
operator `condition ? a : b` is also implemented.

Operator precedence and JavaScript edge-case behavior may differ from a
full JavaScript engine. Use parentheses to make intended grouping
explicit.

Example with explicit grouping:

``` javascript
((t * 3) & (t >> 5)) | ((t >> 2) & 0x7F)
```

# 17. Supported Math functions

The parser currently recognizes these selected functions:

``` text
sin, cos, tan
asin, acos, atan, atan2
sqrt, cbrt, abs
floor, ceil, round, trunc, sign
log, log2, log10, exp
pow, min, max
```

Examples:

``` javascript
Math.sin(t * 0.01)
Math.sqrt(t)
Math.abs(Math.sin(t * 0.02))
Math.max(-1, Math.min(1, Math.sin(t * 0.01)))
```

The current implementation may accept only a limited number of arguments
for some functions. In particular, do not assume `Math.min` or
`Math.max` supports an arbitrary-length argument list unless the source
has been extended to do so.

Functions not in the supported list, such as `Math.random`, `Math.floor`
is supported, but `Date.now`, `console.log`, or browser APIs are not
part of this expression interpreter.

# 18. Bytebeat examples

The following examples are expression strings, not complete JavaScript
programs. Create a player and pass one expression to `BYTEBEAT`.

Example A --- basic pulse-like pattern:

``` java
libbytebeat.BYTEBEAT("example_a", "t * (t >> 5 | t >> 8)");
libbytebeat.INIT("example_a");
```

Example B --- shifted bit pattern:

``` java
libbytebeat.BYTEBEAT("example_b", "(t >> 4) | (t * 3)");
libbytebeat.INIT("example_b");
```

Example C --- combined bitwise pattern:

``` java
libbytebeat.BYTEBEAT(
    "example_c",
    "((t * 5) & (t >> 7)) | ((t * 3) & (t >> 10))"
);
libbytebeat.INIT("example_c");
```

Example D --- masked output:

``` java
libbytebeat.BYTEBEAT("example_d", "(t * 9) & 255");
libbytebeat.INIT("example_d");
```

These formulas are starting points. Their sound depends on sample rate,
output type, volume, and the exact parser implementation.

# 19. Signed Bytebeat examples

For signed bytebeat, use `Signed_Bytebeat` and expressions that
intentionally produce signed values.

Example:

``` java
libbytebeat.TYPE("signed_demo", "Signed_Bytebeat");
libbytebeat.BYTEBEAT("signed_demo", "(t * 7) >> 4");
libbytebeat.INIT("signed_demo");
```

Signed conversion is different from unsigned 8-bit conversion. The same
numeric expression can sound different under different output types.

Keep the result range in mind. Values outside the expected signed range
may wrap or be narrowed by the implementation.

# 20. Floatbeat examples

Floatbeat interprets the expression result as a floating-point amplitude
and clamps it to the range -1.0 through 1.0.

A sine wave:

``` java
libbytebeat.TYPE("sine", "Floatbeat");
libbytebeat.BYTEBEAT("sine", "Math.sin(t * 0.04)");
libbytebeat.INIT("sine");
```

A quieter sine wave:

``` java
libbytebeat.BYTEBEAT("soft_sine", "Math.sin(t * 0.04) * 0.2");
libbytebeat.TYPE("soft_sine", "Floatbeat");
libbytebeat.VOLUME("soft_sine", 70);
libbytebeat.INIT("soft_sine");
```

The output is clamped, so values larger than 1 or smaller than -1 do not
become proportionally louder. Scale the formula intentionally.

# 21. Funcbeat examples and limits

The current `Funcbeat` implementation is a simple convenience parser. It
looks for a `return` expression in a function-like string and extracts a
basic expression.

Example shape:

``` java
libbytebeat.TYPE("func_demo", "Funcbeat");
libbytebeat.BYTEBEAT(
    "func_demo",
    "function(t) { return Math.sin(t * 0.03); }"
);
libbytebeat.INIT("func_demo");
```

This does not execute a JavaScript function. It extracts a simple return
expression and evaluates that expression using the same limited parser.

Complex function bodies, multiple statements, local variables, loops,
nested functions, closures, and arbitrary JavaScript control flow are
not supported.

# 22. Multiple simultaneous players

Each player is identified by its ID. You can create separate players
with different expressions and settings.

Example:

``` java
libbytebeat.BYTEBEAT("layer_one", "t * (t >> 5)");
libbytebeat.BYTEBEAT("layer_two", "(t * 3) & (t >> 8)");

libbytebeat.HZ("layer_one", 22050);
libbytebeat.HZ("layer_two", 22050);

libbytebeat.VOLUME("layer_one", 45);
libbytebeat.VOLUME("layer_two", 25);

libbytebeat.INIT("layer_one");
libbytebeat.INIT("layer_two");
```

Multiple `AudioTrack` instances can increase CPU use and compete for
audio resources. Start with one player and add layers gradually.

Always stop players when they are no longer needed. `STOPALL()` is
useful when leaving a screen or shutting down a sound session.

# 23. Android Activity integration

A basic integration can create a player from an Activity button. Keep
audio operations out of frequently called UI methods such as `onDraw` or
a rapid timer callback.

Example button listener:

``` java
playButton.setOnClickListener(v -> {
    libbytebeat.BYTEBEAT("ui_sound", "t * (t >> 5)");
    libbytebeat.HZ("ui_sound", 22050);
    libbytebeat.VOLUME("ui_sound", 50);
    libbytebeat.INIT("ui_sound");
});
```

Pause and stop buttons:

``` java
pauseButton.setOnClickListener(v -> {
    libbytebeat.PAUSE("ui_sound");
});

stopButton.setOnClickListener(v -> {
    libbytebeat.STOP("ui_sound");
});
```

If your Activity can be recreated, do not assume static player state is
automatically restored correctly. Decide whether playback should
continue across configuration changes, navigation, or process
recreation.

# 24. Lifecycle management

Audio playback should have an explicit owner. Decide whether the
Activity, a foreground service, or another application component is
responsible for the player lifecycle.

For short UI sounds, stopping playback when the screen is no longer
active may be sufficient.

For longer playback that must continue while the app is in the
background, use an Android service and follow the foreground-service
rules for the Android versions you target.

Do not leave a player running accidentally after the user exits the
feature that started it.

A simple Activity cleanup example is:

``` java
@Override
protected void onDestroy() {
    libbytebeat.STOPALL();
    super.onDestroy();
}
```

This cleanup policy is appropriate only when the Activity owns all
LibBytebeat players. If another component owns playback, do not stop its
players from an unrelated Activity.

# 25. Threading and performance

Audio generation happens on a background thread in `BytebeatPlayer`. Do
not run the sample-generation loop on the Android main thread.

The expression parser is evaluated repeatedly. Parsing or evaluating
complicated expressions for every sample can consume significant CPU
time.

Prefer short expressions, avoid unnecessary nested function calls, and
begin with a moderate sample rate.

A future optimization would parse the expression once into an abstract
syntax tree or bytecode representation, then evaluate the compiled
representation for each sample.

Do not update UI widgets from the audio thread. Post UI updates to the
main thread using Android's normal thread-safe mechanisms.

# 26. Audio quality and sample-rate tradeoffs

A higher sample rate increases the number of generated samples each
second. This can improve frequency response but increases computation
and data throughput.

A lower sample rate can reduce CPU demand, but may produce a narrower or
rougher sound.

Start testing at 22,050 Hz or 44,100 Hz, then measure performance on the
target device.

Audio quality is affected by expression design, output type, sample
rate, PCM conversion, Android audio routing, and the device's hardware.

The library does not guarantee identical sound on every device. Android
audio implementations and output hardware can differ.

# 27. Error handling

Invalid IDs, null or empty expressions, unsupported type names, and
out-of-range configuration values should be treated as programming
errors.

Wrap API calls that can throw exceptions when the app needs to display a
friendly error message.

Example:

``` java
try {
    libbytebeat.BYTEBEAT("test", "t * (t >> 5)");
    libbytebeat.INIT("test");
} catch (IllegalArgumentException | IllegalStateException error) {
    android.util.Log.e("LibBytebeat", "Unable to start player", error);
}
```

The exact exception types depend on the implementation. Check the source
code if you change validation or lifecycle behavior.

A parser failure may also stop audio generation. Inspect Logcat for the
error tag used by `BytebeatPlayer` and `ExpressionParser`.

# 28. Common mistakes

**Calling `INIT` before `BYTEBEAT`:** create the player first.

**Changing HZ while playing:** stop and recreate the player before
changing sample rate.

**Changing TYPE while playing:** configure the type before starting
playback.

**Using the wrong type spelling:** use `Bytebeat`, `Signed_Bytebeat`,
`Floatbeat`, or `Funcbeat` exactly.

**Using a duplicate ID unintentionally:** each ID identifies one player.
Use distinct IDs for independent sounds.

**Assuming full JavaScript support:** the parser supports only its
documented subset.

**Forgetting to stop playback:** call `STOP(id)` or `STOPALL()` when the
owning feature is finished.

**Expecting a stopped player to resume:** create it again with
`BYTEBEAT` and initialize it.

# 29. Troubleshooting: no sound

Check that the player was created before `INIT` was called.

Check that the ID passed to `BYTEBEAT` exactly matches the ID passed to
`INIT`.

Check that the device media volume is not muted and that audio is routed
to the expected output.

Try a simple known expression such as `t` or `(t * 5) & 255`.

Try a different sample rate, such as 22050.

Check Logcat for `AudioTrack` initialization failures or parser
exceptions.

Verify that the audio thread starts and that `AudioTrack` is
successfully initialized in the current source version.

If the expression returns a constant or values outside the useful range
for the selected output type, the result may sound silent or distorted.

# 30. Troubleshooting: distorted or unexpected sound

Check the selected output type. Bytebeat, Signed_Bytebeat, and Floatbeat
interpret values differently.

For Floatbeat, keep the expression result near the range -1.0 to 1.0.

For bytebeat formats, inspect the low 8 bits or signed byte range of the
expression result.

Reduce the configured volume while testing. A clipped signal can sound
harsh.

Add parentheses to remove ambiguity about operator grouping.

Test the expression in a small isolated player before combining it with
other layers.

# 31. Troubleshooting: parser errors

Confirm that every opening parenthesis has a matching closing
parenthesis.

Use only supported function names and operators.

Check that function calls use the supported `Math.name(...)` or bare
function syntax recognized by the parser.

Do not include declarations, imports, loops, assignments, or statements
unless you have extended the parser to support them.

For `Funcbeat`, use a simple function-like string with one return
expression. Complex function bodies are outside the current
implementation.

If an expression compiles in a browser or Node.js but fails in
LibBytebeat, that does not necessarily indicate a bug: LibBytebeat is
not a complete JavaScript engine.

# 32. Security and untrusted expressions

Treat expressions from external users as untrusted input.

The parser is limited, but it still performs computation. A very
complicated expression can consume CPU and affect audio responsiveness.

Do not add unrestricted file, network, reflection, or Android API access
to the expression evaluator.

If you extend the language, validate token count, nesting depth,
expression length, and evaluation cost.

Never assume that a custom expression parser is a security sandbox for
arbitrary scripts. Keep it isolated from sensitive application
functionality.

# 33. Recommended setup order

Use this order when configuring a player:

1.  Choose a unique ID.
2.  Set the sample rate.
3.  Set the output type.
4.  Set the volume.
5.  Create the expression with `BYTEBEAT`.
6.  Start it with `INIT`.
7.  Pause or resume as needed.
8.  Stop it when finished.

Example:

``` java
String id = "main_track";

libbytebeat.HZ(id, 22050);
libbytebeat.TYPE(id, "Bytebeat");
libbytebeat.VOLUME(id, 65);
libbytebeat.BYTEBEAT(id, "(t * 5) & (t >> 7)");
libbytebeat.INIT(id);
```

Configuration should be applied before playback because the current
player implementation does not support changing sample rate or type
while running.

# 34. Complete minimal example

This example creates one player, starts it, pauses it, resumes it, and
stops it.

``` java
package com.example.bytebeattest;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;

import libbytebeat.libbytebeat;

public class MainActivity extends Activity {

    private static final String PLAYER_ID = "demo";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);

        Button play = new Button(this);
        play.setText("Play");

        Button pause = new Button(this);
        pause.setText("Pause");

        Button resume = new Button(this);
        resume.setText("Resume");

        Button stop = new Button(this);
        stop.setText("Stop");

        layout.addView(play);
        layout.addView(pause);
        layout.addView(resume);
        layout.addView(stop);

        setContentView(layout);

        play.setOnClickListener(v -> {
            try {
                libbytebeat.HZ(PLAYER_ID, 22050);
                libbytebeat.TYPE(PLAYER_ID, "Bytebeat");
                libbytebeat.VOLUME(PLAYER_ID, 60);
                libbytebeat.BYTEBEAT(
                    PLAYER_ID,
                    "t * (t >> 5 | t >> 8)"
                );
                libbytebeat.INIT(PLAYER_ID);
            } catch (Exception error) {
                android.util.Log.e("BytebeatDemo", "Play failed", error);
            }
        });

        pause.setOnClickListener(v -> {
            libbytebeat.PAUSE(PLAYER_ID);
        });

        resume.setOnClickListener(v -> {
            libbytebeat.RESUME(PLAYER_ID);
        });

        stop.setOnClickListener(v -> {
            libbytebeat.STOP(PLAYER_ID);
        });
    }

    @Override
    protected void onDestroy() {
        libbytebeat.STOP(PLAYER_ID);
        super.onDestroy();
    }
}
```

This is a minimal demonstration, not a complete production audio
service. A production app should define a clear playback owner and
handle Android audio focus and lifecycle requirements.

# 35. Complete multi-player example

The following example demonstrates two independent players with separate
IDs and volume levels.

``` java
import libbytebeat.libbytebeat;

public final class SoundSession {

    private static final String BASS_ID = "bass_layer";
    private static final String LEAD_ID = "lead_layer";

    private SoundSession() {
    }

    public static void start() {
        libbytebeat.HZ(BASS_ID, 22050);
        libbytebeat.TYPE(BASS_ID, "Bytebeat");
        libbytebeat.VOLUME(BASS_ID, 35);
        libbytebeat.BYTEBEAT(
            BASS_ID,
            "(t * 3) & (t >> 6)"
        );

        libbytebeat.HZ(LEAD_ID, 22050);
        libbytebeat.TYPE(LEAD_ID, "Floatbeat");
        libbytebeat.VOLUME(LEAD_ID, 20);
        libbytebeat.BYTEBEAT(
            LEAD_ID,
            "Math.sin(t * 0.04)"
        );

        libbytebeat.INIT(BASS_ID);
        libbytebeat.INIT(LEAD_ID);
    }

    public static void pause() {
        libbytebeat.PAUSE(BASS_ID);
        libbytebeat.PAUSE(LEAD_ID);
    }

    public static void resume() {
        libbytebeat.RESUME(BASS_ID);
        libbytebeat.RESUME(LEAD_ID);
    }

    public static void stop() {
        libbytebeat.STOP(BASS_ID);
        libbytebeat.STOP(LEAD_ID);
    }
}
```

Do not assume that two players will be perfectly synchronized. They use
separate playback objects and scheduling can vary by device.

# 36. Expression cookbook

This section provides small expression ideas for experimentation. They
are not guaranteed to sound identical across sample rates or output
types.

**Bitwise pulse**

``` javascript
(t * 5) & (t >> 7)
```

**Layered bit pattern**

``` javascript
((t * 3) & (t >> 8)) | ((t * 5) & (t >> 10))
```

**Slow mathematical wave**

``` javascript
Math.sin(t * 0.01)
```

**Modulated wave**

``` javascript
Math.sin(t * (0.01 + Math.sin(t * 0.0001) * 0.005))
```

**Absolute wave**

``` javascript
Math.abs(Math.sin(t * 0.02)) * 0.5
```

**Clamped mathematical value**

``` javascript
Math.max(-1, Math.min(1, Math.sin(t * 0.03)))
```

**Integer mask**

``` javascript
(t * 11) & 255
```

Start with one expression at a time. If an expression fails, reduce it
to a smaller form and add operators back one by one.

# 37. Extending the parser

If you want more syntax, implement it explicitly in
`ExpressionParser.java`. Do not simply describe unsupported syntax in
the README and assume it works.

A robust extension usually has three stages: tokenization, parsing, and
evaluation.

Tokenization converts source text into tokens such as numbers,
identifiers, operators, and parentheses.

Parsing converts tokens into a structured representation while
respecting operator precedence and associativity.

Evaluation computes the expression using the current value of `t`.

For audio performance, parse once when the player is created and
evaluate a compiled expression for each sample. Avoid reparsing the
entire source string for every sample.

Add tests for precedence, numeric conversion, edge cases, invalid input,
and representative bytebeat formulas before changing the parser.

# 38. Known limitations

This implementation is not ECMAScript-compliant and does not provide a
full JavaScript runtime.

It does not support arbitrary JavaScript functions, objects, arrays,
classes, modules, promises, async functions, loops, declarations,
assignments, or browser and Node.js APIs.

`Funcbeat` supports only a simple return-expression form.

Some JavaScript operator precedence and conversion edge cases may differ
from the ECMAScript specification.

Some functions may have fewer supported arguments than their JavaScript
equivalents.

The expression is evaluated repeatedly during sample generation, so
complex formulas may have a performance cost.

These limitations should be checked against the actual source version
included in your project. If the implementation changes, update this
guide to match it.

# 39. Compatibility notes

LibBytebeat relies on Android audio APIs available through the Android
SDK. Compile it in an Android project with a compatible compile SDK.

The Java source itself is not tied to a specific CPU ABI in the way a
native `.so` library is.

This does not mean every Android device has identical audio latency,
sample-rate support, or playback behavior.

Test on physical devices and on the Android versions your application
supports.

If you package LibBytebeat as an Android library, publish or include the
library module using your project's normal Gradle dependency setup.

# 40. Release checklist

Before shipping an app that uses LibBytebeat, verify the following:

-   All three source files compile in the intended Android project.
-   Package declarations and directory paths match.
-   A simple expression plays successfully.
-   Invalid expressions fail without crashing the whole app.
-   Sample rate and type are configured before playback.
-   Volume values are within 0--100.
-   Every player has a unique ID.
-   Players are stopped when no longer needed.
-   Multiple-player behavior is tested on target devices.
-   CPU usage is acceptable during extended playback.
-   The app handles lifecycle changes intentionally.
-   Documentation matches the exact source code being shipped.

Do not claim support for arbitrary JavaScript unless a real JavaScript
engine has been integrated and tested.

# 41. FAQ

**Does LibBytebeat require Rhino?**

No. The version described here uses a custom Java expression parser. It
does not include Rhino.

**Can it execute any JavaScript expression?**

No. It supports a limited JavaScript-like expression syntax. Arbitrary
JavaScript requires a complete JavaScript engine or a much larger
implementation.

**Does it require native `.so` files?**

The Java implementation described here does not require an
architecture-specific native library.

**Can I play multiple sounds?**

Yes. Create players with different IDs. Keep in mind that multiple audio
streams increase resource usage and are not guaranteed to be
sample-synchronized.

**Can I change HZ while playing?**

Not in the current implementation. Stop and recreate the player with the
new configuration.

**Can I change TYPE while playing?**

Not in the current implementation. Configure the type before starting.

**Does STOP pause the sound?**

No. `STOP` stops and removes the player. Use `PAUSE` if you intend to
resume the same player.

**Can I restart a stopped ID?**

Create the player again with `BYTEBEAT`, configure it, and call `INIT`.

**Why does a formula sound different from a browser demo?**

The parser, sample rate, output conversion, volume, audio device, and
runtime behavior may differ.

# 42. Glossary

**Bytebeat:** A style of algorithmic audio in which compact integer or
bitwise formulas generate sound.

**Sample:** One numerical audio value at a point in the generated
stream.

**Sample rate:** The number of samples generated per second, measured in
hertz.

**PCM:** Pulse-code modulation, a common representation of digital audio
samples.

**PCM16:** Signed 16-bit PCM audio. The player converts expression
values into this format before writing to `AudioTrack`.

**AudioTrack:** Android's low-level API for streaming audio data to an
output device.

**Expression parser:** Code that recognizes a limited expression
language and evaluates it.

**Player ID:** A string key used by LibBytebeat to identify one player.

**Floatbeat:** In this implementation, a mode that interprets the
expression as a normalized floating-point amplitude.

**Funcbeat:** In this implementation, a simple function-like input form
that extracts a return expression; it is not a JavaScript function
runtime.

# 43. Final usage pattern
