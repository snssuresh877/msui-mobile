#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JNI_OUT="$ROOT_DIR/android/app/src/main/jniLibs"
BUILD_TYPE="${1:-debug}"

command -v cargo-ndk >/dev/null 2>&1 || {
    echo "error: cargo-ndk is required (cargo install cargo-ndk)" >&2
    exit 1
}
command -v rustup >/dev/null 2>&1 || {
    echo "error: rustup is required" >&2
    exit 1
}

if ! rustup target list --installed | grep -q '^aarch64-linux-android$'; then
    echo "error: install Rust target first: rustup target add aarch64-linux-android" >&2
    exit 1
}

echo "==> Running Rust core unit tests"
cargo test --manifest-path "$ROOT_DIR/Cargo.toml" -p msui-mobile-core

echo "==> Building libmsui_mobile_jni.so for arm64-v8a ($BUILD_TYPE)"
mkdir -p "$JNI_OUT"
if [[ "$BUILD_TYPE" == "release" ]]; then
    cargo ndk -t arm64-v8a -o "$JNI_OUT" build \
        --manifest-path "$ROOT_DIR/Cargo.toml" \
        -p msui-mobile-jni --release
    (cd "$ROOT_DIR/android" && ./gradlew assembleRelease)
else
    cargo ndk -t arm64-v8a -o "$JNI_OUT" build \
        --manifest-path "$ROOT_DIR/Cargo.toml" \
        -p msui-mobile-jni
    (cd "$ROOT_DIR/android" && ./gradlew assembleDebug)
fi

echo "==> Done. Check android/app/build/outputs/apk/$BUILD_TYPE/"
