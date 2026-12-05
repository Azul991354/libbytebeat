
# LibBytebeat

**A lightweight Java Bytebeat audio library for Android.**

LibBytebeat is an Android audio library that interprets Bytebeat-style expressions using a custom Java expression parser.

It uses Android's `AudioTrack` API to generate and play audio without requiring native `.so` libraries or external JavaScript engines.

## Features

- Custom Java expression interpreter.
- No Rhino dependency.
- No JavaScript engine dependency.
- No JNI or native `.so` files.
- Multiple independent audio players.
- Custom player IDs.
- Adjustable sample rate (HZ).
- Four audio formats.
- Volume control.
- Pause and resume.
- Stop individual players or all players.
- Mathematical functions and bitwise operators.

## Project structure

```text
LibBytebeat/
├── README.md
├── LICENSE
└── src/
    └── main/
        └── java/
            └── libbytebeat/
                ├── libbytebeat.java
                ├── BytebeatPlayer.java
                └── ExpressionParser.java
```

## How it works

LibBytebeat has three main components.

### 1. libbytebeat.java

The public API of the library.

It manages player instances, configurations, IDs, volume, sample rate and playback controls.

### 2. BytebeatPlayer.java

The audio engine.

It uses Android `AudioTrack` to play generated PCM audio.

Each player has its own audio thread and sample counter.

### 3. ExpressionParser.java

The expression interpreter.

It reads expressions and evaluates them using Java.

The variable `t` represents the current sample position.

For example:

```javascript
(t * 5 & t >> 7)
```

The interpreter calculates a result for each sample, which is converted into PCM audio.

**Important:** LibBytebeat implements a JavaScript-like expression syntax, not a complete JavaScript engine. Arbitrary JavaScript programs, objects, arrays, loops, and external JavaScript APIs are not supported.

## Audio formats

LibBytebeat supports four audio formats.

| Format | Description |
|---|---|
| Bytebeat | Unsigned 8-bit style samples |
| Signed_Bytebeat | Signed 8-bit style samples |
| Floatbeat | Normalized floating-point samples |
| Funcbeat | Function-style expressions returning normalized samples |

### Bytebeat

Traditional unsigned 8-bit style Bytebeat.

```java
libbytebeat.TYPE("demo", "Bytebeat");

libbytebeat.BYTEBEAT(
    "demo",
    "(t * 5 & t >> 7) | (t * 3 & t >> 10)"
);

libbytebeat.INIT("demo");
```

### Signed_Bytebeat

Signed 8-bit style samples.

```java
libbytebeat.TYPE("demo", "Signed_Bytebeat");

libbytebeat.BYTEBEAT(
    "demo",
    "(t * 5 & t >> 7) - 128"
);

libbytebeat.INIT("demo");
```

### Floatbeat

Floatbeat expressions return values between `-1.0` and `1.0`.

```java
libbytebeat.TYPE("demo", "Floatbeat");

libbytebeat.BYTEBEAT(
    "demo",
    "Math.sin(t * 0.05) * 0.5"
);

libbytebeat.INIT("demo");
```

Values outside this range are clamped.

### Funcbeat

Funcbeat accepts a function-style expression.

```java
libbytebeat.TYPE("demo", "Funcbeat");

libbytebeat.BYTEBEAT(
    "demo",
    "function(t) { return Math.sin(t * 0.05); }"
);

libbytebeat.INIT("demo");
```

The function must contain a `return` expression.

## Basic usage

### Create a player

```java
libbytebeat.BYTEBEAT(
    "player1",
    "(t * 5 & t >> 7)"
);
```

The first argument is the player ID.

The second argument is the expression.

### Initialize playback

```java
libbytebeat.INIT("player1");
```

### Set sample rate

```java
libbytebeat.HZ("player1", 22050);
```

The supported configuration range is 1000–192000 Hz, although actual hardware support may vary.

Set the sample rate before initializing playback.

### Set audio type

```java
libbytebeat.TYPE("player1", "Bytebeat");
```

Available values:

- `Bytebeat`
- `Signed_Bytebeat`
- `Floatbeat`
- `Funcbeat`

Set the type before initializing playback.

### Set volume

```java
libbytebeat.VOLUME("player1", 75);
```

Volume ranges from 0 to 100.

String values are also supported:

```java
libbytebeat.VOLUME("player1", "50");
```

### Pause playback

```java
libbytebeat.PAUSE("player1");
```

### Resume playback

```java
libbytebeat.RESUME("player1");
```

### Stop playback

```java
libbytebeat.STOP("player1");
```

### Stop all players

```java
libbytebeat.STOPALL();
```

### Check player status

```java
boolean playing = libbytebeat.ISPLAYING("player1");

boolean paused = libbytebeat.ISPAUSED("player1");
```

### Clear player configuration

```java
libbytebeat.CLEARCONFIG("player1");
```

This stops the player and removes its saved configuration.

## Multiple players

LibBytebeat supports multiple independent players.

```java
libbytebeat.TYPE("bass", "Floatbeat");
libbytebeat.BYTEBEAT(
    "bass",
    "Math.sin(t * 0.03) * 0.5"
);

libbytebeat.TYPE("lead", "Bytebeat");
libbytebeat.BYTEBEAT(
    "lead",
    "(t * 7 & t >> 6)"
);

libbytebeat.INIT("bass");
libbytebeat.INIT("lead");
```

Each player has its own ID, sample counter, volume and configuration.

## Complete example

```java
// Configure the player
libbytebeat.HZ("music", 22050);
libbytebeat.TYPE("music", "Bytebeat");
libbytebeat.VOLUME("music", 80);

// Create the expression
libbytebeat.BYTEBEAT(
    "music",
    "(t * 5 & t >> 7) | (t * 3 & t >> 10)"
);

// Start playback
libbytebeat.INIT("music");

// Pause
libbytebeat.PAUSE("music");

// Resume
libbytebeat.RESUME("music");

// Change volume
libbytebeat.VOLUME("music", 50);

// Stop
libbytebeat.STOP("music");
```

## Supported expression syntax

The custom parser supports a subset of JavaScript-style expressions.

### Arithmetic operators

| Operator | Operation |
|---|---|
| `+` | Addition |
| `-` | Subtraction |
| `*` | Multiplication |
| `/` | Division |
| `%` | Modulo |
| `**` | Exponentiation |

### Bitwise operators

| Operator | Operation |
|---|---|
| `&` | Bitwise AND |
| `\|` | Bitwise OR |
| `^` | Bitwise XOR |
| `~` | Bitwise NOT |
| `<<` | Left shift |
| `>>` | Signed right shift |
| `>>>` | Unsigned right shift |

### Comparison and logical operators

- `==`
- `===`
- `!=`
- `!==`
- `<`
- `>`
- `<=`
- `>=`
- `&&`
- `||`
- `!`
- `?:`

### Mathematical functions

The current parser includes:

- `Math.sin()`
- `Math.cos()`
- `Math.tan()`
- `Math.asin()`
- `Math.acos()`
- `Math.atan()`
- `Math.atan2()`
- `Math.sqrt()`
- `Math.cbrt()`
- `Math.abs()`
- `Math.floor()`
- `Math.ceil()`
- `Math.round()`
- `Math.trunc()`
- `Math.sign()`
- `Math.log()`
- `Math.log2()`
- `Math.log10()`
- `Math.exp()`
- `Math.pow()`
- `Math.min()`
- `Math.max()`

Constants:

- `Math.PI`
- `Math.E`

## Configuration rules

1. Configure HZ before starting the player.
2. Configure TYPE before starting the player.
3. Create the expression with `BYTEBEAT()`.
4. Start playback with `INIT()`.
5. Stop the player before changing HZ or TYPE.
6. Use a unique ID for each independent player.

## Limitations

- This is not a complete JavaScript engine.
- JavaScript objects, arrays, loops and arbitrary statements are not supported.
- Only implemented mathematical functions can be used.
- Funcbeat currently supports a simple function containing a return expression.
- Audio hardware may not support every sample rate.
- Expression evaluation happens repeatedly for each sample and may consume CPU.

## Android compatibility

LibBytebeat uses Android APIs:

- `android.media.AudioTrack`
- `android.media.AudioFormat`
- `android.media.AudioManager`

It does not require architecture-specific native binaries.

## License

See the LICENSE file.
