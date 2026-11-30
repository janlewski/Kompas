# SQLCipher spike

Checked 2026-11-30 against `net.zetetic:sqlcipher-android:4.20.0` and Room 2.8.5.

## Raw key

The database key is 32 random bytes, wrapped by an Android Keystore AES-256-GCM key and stored in `noBackupFilesDir/dbkey.bin`. SQLCipher receives it as a raw key (`x'<64 hex chars>'`), so it does not run a second passphrase KDF. The bytes are already random. A second KDF would only add open latency. This matches the decision in the README and in IMPLEMENTATION.md §16.

The key blob is replaced by writing `dbkey.bin.tmp`, syncing it, and renaming it over `dbkey.bin`. The previous file is not deleted first. Android's `AtomicFile` moves the existing file aside before the new bytes are written, so a crash in that gap can leave no file under the name the next start looks for. A leftover temp file is recovered only when `dbkey.bin` itself is missing and the temp file decodes as a complete blob.

## 16 KB page size

`PT_LOAD` alignment was read from the four `libsqlcipher.so` files inside the 4.20.0 AAR.

| ABI | LOAD `p_align` |
|---|---|
| arm64-v8a | 16384 |
| armeabi-v7a | 16384 |
| x86_64 | 16384 |
| x86 | 16384 |

All four are 16 KB aligned.

## Open time

Not measured on a low-end phone.

One sample from the instrumented test `DatabaseOpenTest`, on the `Medium_Phone_API_35` emulator (arm64, SwiftShader), 2026-11-30:

| Open | Time |
|---|---|
| First open in that test, including key generation and schema creation | 481 ms |
| Reopen of the same database in the same process | 16 ms |

The warm number does not include process start or `System.loadLibrary`. It is not a substitute for a low-end device measurement.
