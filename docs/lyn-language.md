# Lyn — Language Reference (Core Subset)

Lyn is the systems language of Exelyn Research. It compiles ahead of time to a
statically linked binary with explicit allocation and no runtime garbage
collector. This document covers the subset used by the EXCODE Core Engine and by
the editor's syntax and completion services.

## 1. Lexical structure

| Element | Form |
| --- | --- |
| Line comment | `// text` |
| Block comment | `/* text */` (nesting allowed) |
| Doc comment | `/// text` |
| String | `"text ${expr}"` with interpolation |
| Raw string | `r"no escapes"` |
| Character | `'a'`, `'\n'` |
| Number | `42`, `1_000`, `0xFF`, `0b1010`, `3.14`, `2.5e-3` |
| Byte literal | `b'\x1b'` |
| Identifier | `[a-z_][a-z0-9_]*`, types `[A-Z][A-Za-z0-9]*` |
| Attribute | `@inline`, `@export`, `@packed`, `@no_panic` |

## 2. Declarations

```lyn
mod pty

use core::mem
use core::io::{Reader, Writer}

pub const MAX_FRAME: usize = 65_536

pub type Handle = u32

pub struct Session {
    pub pid: i32,
    fd: i32,
}

pub enum Event {
    Output { session: Handle, bytes: usize },
    Exit(Handle),
}

pub trait Sink {
    fn write(self: &mut Self, buf: &[u8]) -> Result<usize, IoError>
}

impl Sink for Session {
    fn write(self: &mut Self, buf: &[u8]) -> Result<usize, IoError> {
        return io::write(self.fd, buf)
    }
}
```

## 3. Functions

```lyn
@inline
fn clamp(value: i32, low: i32, high: i32) -> i32 {
    if value < low { return low }
    if value > high { return high }
    return value
}

pub fn spawn(argv: &[str]) -> Result<Session, SpawnError> {
    let mut session = Session { pid: 0, fd: -1 }
    let pid = os::fork_exec(argv)?
    session.pid = pid
    return Ok(session)
}
```

- Last expression of a block is its value when the block is used as an
  expression.
- `?` propagates `Result`/`Option` failure to the caller.
- `defer { ... }` runs at scope exit, in reverse declaration order.

## 4. Control flow

```lyn
match event {
    Event::Exit(code) => log::info("exit ${code}"),
    Event::Output { bytes, .. } if bytes > 0 => metrics::record(bytes),
    _ => {}
}

for item in list {
    if item.ready { continue }
    handle(item)
}

while let Some(chunk) = reader.next() {
    sink.write(chunk)
}
```

## 5. Memory

- `alloc` / `free` from `core::mem`; `Vec<T>` and `Map<K, V>` grow geometrically
  and are released deterministically at scope exit.
- `Region` gives a bump arena: `region.alloc::<T>()`, freed as one unit.
- `&T` is a shared borrow, `&mut T` is exclusive. Borrows are checked at compile
  time.

## 6. Standard types

`i8 i16 i32 i64 isize` · `u8 u16 u32 u64 usize` · `f32 f64` · `bool` · `str` ·
`bytes` · `void` · `Result<T, E>` · `Option<T>` · `Vec<T>` · `Map<K, V>` ·
`Slice<T>` · `Region`

## 7. Project manifest

`lyn.json` at the module root:

```json
{
  "name": "excode-core",
  "version": "0.1.0",
  "entry": "src/main.lyn",
  "target": "aarch64-linux-android",
  "allocator": "region",
  "modules": ["fs", "pty", "buffer", "syntax", "agent", "distro", "models", "ipc"]
}
```
