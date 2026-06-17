# Reproduction: CLI prompt color has poor contrast on dark terminal background

## Summary

The Trino CLI prompt (`trino>`) is rendered in **dark gray**, which is hard to read on a
dark terminal background.

## Root cause

The prompt is colored in [`InputReader.colored()`](client/trino-cli/src/main/java/io/trino/cli/InputReader.java#L97-L100):

```java
private static String colored(String value)
{
    return new AttributedString(value, DEFAULT.foreground(BRIGHT)).toAnsi();
}
```

In jline `4.0.15` (the version used by the CLI, see
[client/trino-cli/pom.xml](client/trino-cli/pom.xml#L22)), `AttributedStyle.BRIGHT` is **not**
a brightness/bold modifier — it is the constant `8`:

```
BLACK=0 RED=1 GREEN=2 YELLOW=3 BLUE=4 MAGENTA=5 CYAN=6 WHITE=7 BRIGHT=8
```

So `DEFAULT.foreground(BRIGHT)` == `foreground(8)` == ANSI color index 8 = **"bright black"
(dark gray)**, emitted as the escape sequence `\e[90m`. Dark gray on a dark background = low
contrast / poor readability.

The same `colored()` helper styles both the main prompt
([`InputReader.java:74`](client/trino-cli/src/main/java/io/trino/cli/InputReader.java#L74)) and
the `->` continuation prompt
([`InputReader.java:55`](client/trino-cli/src/main/java/io/trino/cli/InputReader.java#L55)).

## Files involved

| File | Role |
|------|------|
| [Console.java](client/trino-cli/src/main/java/io/trino/cli/Console.java) | CLI REPL loop; builds the prompt **text** (`trino` + `:schema` + `> `). Does not set color. |
| [InputReader.java](client/trino-cli/src/main/java/io/trino/cli/InputReader.java) | Wraps jline's `LineReader`; applies the prompt **color** in `colored()`. This is where the bug is. |
| [InputHighlighter.java](client/trino-cli/src/main/java/io/trino/cli/InputHighlighter.java) | SQL syntax highlighting. Reference: it uses `foreground(BRIGHT).italic()` for *dimmed comments*, confirming `BRIGHT` is the gray/dim color. |

## How to reproduce

### Option A — automated proof test (no running server needed)

[`TestPromptColor`](client/trino-cli/src/test/java/io/trino/cli/TestPromptColor.java) invokes the
real (private) `InputReader.colored()` via reflection and asserts the prompt is emitted with the
dark-gray escape `\e[90m`. It **passes today**, proving the current behavior:

```bash
./mvnw -pl client/trino-cli test -Dtest=TestPromptColor
```

### Option B — observe the running CLI

1. Build the CLI:
   ```bash
   ./mvnw -pl client/trino-cli -am clean install -DskipTests
   ```
2. Launch against a Trino server:
   ```bash
   java -jar client/trino-cli/target/trino-cli-*-executable.jar --server localhost:8080
   ```
3. Set your terminal to a black / very dark background.
4. The `trino>` prompt renders in dim gray — low contrast against the background.

### Option C — isolate the escape code

Build the same `AttributedString` that `colored()` builds and print `.toAnsi()`; the output is
`\e[90mtrino> \e[0m` (SGR 90 = bright black / gray foreground).

## Suggested fix (not applied on this branch)

This branch contains **proof only**. The smallest, theme-agnostic fix is to use bold with the
terminal's default foreground in `colored()`:

```java
return new AttributedString(value, DEFAULT.bold()).toAnsi();
```

`DEFAULT.bold()` emits `\e[1m`, respecting the user's configured foreground color, so it stays
readable on both dark and light backgrounds. It is consistent with existing CLI style (e.g.
`BOLD` keywords in `InputHighlighter`, `BOLD.foreground(...)` in `Trino.java`). The unused
`import static org.jline.utils.AttributedStyle.BRIGHT;` should then be removed.
