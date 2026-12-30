#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NEBULA_DIR="${NEBULA_DIR:-"$ROOT/../Nebula"}"
NDK_DIR="${ANDROID_NDK_HOME:-"${ANDROID_HOME:-}/ndk/27.2.12479018"}"
TOOLCHAIN="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin"
SYSROOT="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/sysroot"

if [[ ! -x "$NEBULA_DIR/build/nebula-stage2" ]]; then
  echo "Compilador Stage2 não encontrado em: $NEBULA_DIR/build/nebula-stage2" >&2
  exit 1
fi
if [[ ! -x "$TOOLCHAIN/aarch64-linux-android26-clang" || ! -x "$TOOLCHAIN/x86_64-linux-android26-clang" ]]; then
  echo "Android NDK 27.2.12479018 não encontrado em: $NDK_DIR" >&2
  exit 1
fi

TEMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TEMP_DIR"' EXIT

(
  cd "$NEBULA_DIR"
  timeout 300s ./build/nebula-stage2 check source/main.nbx
  timeout 300s ./build/nebula-stage2 emit-c source/main.nbx -o "$TEMP_DIR/nebula-compiler.c"
)
test -s "$TEMP_DIR/nebula-compiler.c"

for ABI in arm64-v8a x86_64; do
  if [[ "$ABI" == "arm64-v8a" ]]; then
    CC="$TOOLCHAIN/aarch64-linux-android26-clang"
  else
    CC="$TOOLCHAIN/x86_64-linux-android26-clang"
  fi

  "$CC" -std=c11 -O1 -fbracket-depth=4096 -fPIC -Dmain=nebula_main \
    -c "$TEMP_DIR/nebula-compiler.c" -o "$TEMP_DIR/nebula-$ABI.o"
  "$CC" -std=c11 -O1 -fPIC -I"$SYSROOT/usr/include" \
    -c "$ROOT/app/src/main/cpp/nebula_jni.c" -o "$TEMP_DIR/nebula-jni-$ABI.o"

  mkdir -p "$ROOT/app/src/main/jniLibs/$ABI"
  "$CC" -shared "$TEMP_DIR/nebula-$ABI.o" "$TEMP_DIR/nebula-jni-$ABI.o" \
    -lm -llog -o "$ROOT/app/src/main/jniLibs/$ABI/libnebula.so"
  test -s "$ROOT/app/src/main/jniLibs/$ABI/libnebula.so"
  echo "Biblioteca Nebula compilada: $ABI"
done
