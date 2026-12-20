# Password Manager v2.1.0-beta.1

## About

A local password manager built in Java using AES-256-GCM for authenticated encryption and Argon2id for key derivation. The encrypted vault is stored locally, and the application does not transmit vault data over the network.

This version is a development beta.

## Features

- Separate vault creation and unlock screens
- Master password confirmation and a minimum of 20 characters for new vaults
- Mandatory acknowledgment of the password recovery warning
- Vault entry management: list, add, delete and save
- Manual vault locking
- Adjustable password generator (12–128 characters)
- Password strength estimates
- Password copying with attempted clipboard clearing after 30 seconds
- Background cryptographic and file operations
- Concurrent-instance protection for the same vault

## Security

### Cryptography

- AES-256-GCM authenticated encryption
- Argon2id v1.3 via Bouncy Castle
- Memory cost: 512 MiB
- Iterations: 2
- Parallelism: 4
- Salt: 16 bytes
- Derived key: 32 bytes (256 bits)
- IV: 12 bytes
- Authentication tag: 16 bytes (128 bits)
- A freshly generated random salt and IV for each encryption, with key derivation performed on each save

Vault binary format:

```text
[salt][IV][ciphertext + authentication tag]
```

### Vault and Session Protection

- Temporary-file creation followed by non-overwriting publication of a new vault
- Atomic replacement of existing vault files
- File synchronization before publication and best-effort directory synchronization afterward
- Owner-only permissions (0600) for vault and lock files on supported POSIX filesystems
- Rejection of symbolic links at the vault and lock filenames
- Exclusive per-vault filesystem locking for the application lifetime
- Master password stored as a `char[]`, with best-effort clearing on lock and normal application exit
- Best-effort clearing of temporary password arrays and derived key buffers
- Background writes serialized through the application's mutation worker

The master password cannot be recovered or reset by the application. Keep a separate backup of the encrypted vault and retain the master password securely.

### Vault Storage

| Platform | Default vault path |
|----------|--------------------|
| Linux | `~/.local/share/PasswordManager/vault.dat` |
| Windows | `%APPDATA%\PasswordManager\vault.dat` |

Linux uses `$XDG_DATA_HOME` when set to a valid absolute path. Windows falls back to the user home directory if `APPDATA` is unset or empty. Changes to launch environments can resolve to different vault locations.

The `vault.dat.lock` file remains in the vault directory after the application exits. Its presence alone does not indicate an active lock. Do not remove it while the application is running.

## Known Limitations

- Clipboard clearing is best-effort; clipboard history and other processes can retain copied passwords. The current timer may also clear subsequently copied content.
- JVM memory erasure is not guaranteed.
- Filesystem locking is cooperative and does not prevent external software or older versions from modifying the vault.
- Power-loss durability depends on the filesystem and operating system.
- Windows behavior has not yet been comprehensively tested.
- The application does not protect against a compromised JVM or operating system.
- The application has not undergone an independent security audit. Do not use this beta as the sole store of critical credentials.

## Requirements

- Java 21
- Maven 3.x
- A local filesystem supporting hard links, atomic file replacement and file locking

## How to Build

```bash
git clone https://github.com/GoodDuck558/password-manager.git
cd password-manager
mvn clean package
```

## How to Run

```bash
java -jar target/password-manager-2.1.0-beta.1.jar
```

## Roadmap

- [x] Linux vault path support
- [x] Separate creation and unlock screens
- [x] Master password policy
- [x] Safe vault creation and atomic persistence
- [x] Concurrent-instance protection
- [x] Manual locking and background cryptographic operations
- [ ] Internal authenticated-session enforcement
- [ ] Clipboard lifecycle hardening
- [ ] Automatic locking on inactivity
- [ ] Persistent entry IDs
- [ ] Compromised-password blocklist
- [ ] Improved sensitive memory handling, including stored password fields
- [ ] Dependency security audit
- [ ] Automated regression tests
- [ ] Windows compatibility testing
- [ ] v3: JavaFX UI rewrite
