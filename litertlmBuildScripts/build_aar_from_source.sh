#!/bin/bash
# Build LiteRT-LM Android AAR fully from source (no Maven dependency).
#
# Unlike build_aar.sh, this compiles liblitertlm_jni.so from the LiteRT-LM
# source tree rather than borrowing it from the prebuilt Maven AAR. That means:
#   - Any C++ patch you make to LiteRT-LM is actually picked up.
#   - Native libs are linked with -Wl,-z,max-page-size=16384, satisfying
#     Android 15+ devices that use 16 KB page sizes.
#   - libGemmaModelConstraintProvider.so is bundled alongside
#     liblitertlm_jni.so (since the from-source JNI declares it as a NEEDED
#     dynamic dep, unlike the Maven version which statically links it).
#
# Cost: ~6 minute cold compile (TF/protobuf/LiteRT). Subsequent builds reuse
# the bazel cache and finish in seconds.
#
# Requirements:
#   - Bazel 7.6.1 (matching .bazelversion in LiteRT-LM/)
#   - Android NDK 28.x (28.0.12433566 recommended). ANDROID_NDK_HOME must point
#     at it.
#   - Android SDK with ANDROID_HOME set.
#   - The prebuilt accelerator libs in LiteRT-LM/prebuilt/android_arm64/ must
#     be real ELF binaries, not git-lfs pointer files. If they are 132 bytes
#     each, install git-lfs and run `git lfs pull` inside LiteRT-LM/.
#
# Usage:
#   ./build_aar_from_source.sh
#
# Output:
#   shared/libs/litertlm-android-modified.aar
#     (overwrites the Maven-grafted AAR from build_aar.sh, same filename so
#     the existing Gradle reference keeps working.)

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="${SCRIPT_DIR}/.."
LITERTLM_DIR="${PROJECT_DIR}/LiteRT-LM"
OUTPUT_DIR="${SCRIPT_DIR}/build_from_source"
FINAL_AAR_DIR="${PROJECT_DIR}/shared/libs"
FINAL_AAR="${FINAL_AAR_DIR}/litertlm-android-modified.aar"

# ABIs to build. arm64-v8a covers all real devices; add x86_64 if you need
# emulator support (doubles build time on cold cache).
ABIS=("arm64-v8a")
# ABIS=("arm64-v8a" "x86_64")

# Map an ABI string to (a) the bazel config flag and (b) the prebuilt dir.
abi_to_config() {
    case "$1" in
        arm64-v8a) echo "android_arm64" ;;
        x86_64)    echo "android_x86_64" ;;
        *) echo "❌ Unknown ABI: $1" >&2; exit 1 ;;
    esac
}
abi_to_prebuilt_dir() {
    case "$1" in
        arm64-v8a) echo "android_arm64" ;;
        x86_64)    echo "android_x86_64" ;;
        *) echo "❌ Unknown ABI: $1" >&2; exit 1 ;;
    esac
}

# === Sanity checks ===========================================================

if [ -z "${ANDROID_NDK_HOME}" ] || [ ! -d "${ANDROID_NDK_HOME}" ]; then
    echo "❌ ANDROID_NDK_HOME must point at an installed NDK 28.x"
    echo "   (28.0.12433566 is the tested version)"
    exit 1
fi

ndk_props="${ANDROID_NDK_HOME}/source.properties"
if [ -f "${ndk_props}" ]; then
    ndk_version=$(grep "Pkg.Revision" "${ndk_props}" | cut -d' ' -f3)
    if [[ ${ndk_version} != 28.* ]]; then
        echo "⚠️  NDK version is ${ndk_version}, expected 28.x. Continuing anyway."
    fi
fi

if [ -z "${ANDROID_HOME}" ] || [ ! -d "${ANDROID_HOME}" ]; then
    echo "❌ ANDROID_HOME must point at the Android SDK."
    exit 1
fi

if ! command -v bazel >/dev/null 2>&1; then
    echo "❌ bazel not found. Install bazel 7.6.1 (or bazelisk)."
    exit 1
fi

if ! command -v patchelf >/dev/null 2>&1; then
    echo "❌ patchelf not found. Install it (used to add the JNI as a NEEDED dep"
    echo "   of the prebuilt accelerators so their LiteRt* symbols resolve)."
    exit 1
fi

LITERTLM_DIR=$(cd "${LITERTLM_DIR}" && pwd)
mkdir -p "${OUTPUT_DIR}" "${FINAL_AAR_DIR}"
OUTPUT_DIR=$(cd "${OUTPUT_DIR}" && pwd)

# Quick check: are the prebuilts real or LFS pointers?
sample_prebuilt="${LITERTLM_DIR}/prebuilt/android_arm64/libGemmaModelConstraintProvider.so"
if [ -f "${sample_prebuilt}" ]; then
    sample_size=$(stat -c%s "${sample_prebuilt}" 2>/dev/null || stat -f%z "${sample_prebuilt}")
    if [ "${sample_size}" -lt 1000 ]; then
        echo "❌ ${sample_prebuilt} is only ${sample_size} bytes — looks like an"
        echo "   unresolved git-lfs pointer. Install git-lfs and run"
        echo "   'git lfs pull' inside ${LITERTLM_DIR}."
        exit 1
    fi
else
    echo "❌ Missing ${sample_prebuilt}. Did the submodule clone correctly?"
    exit 1
fi

echo "=== Build setup ============================================="
echo "  LiteRT-LM:  ${LITERTLM_DIR}"
echo "  Output AAR: ${FINAL_AAR}"
echo "  ABIs:       ${ABIS[*]}"
echo "  NDK:        ${ANDROID_NDK_HOME}"
echo ""

# === Patch LiteRtLmJni: internal -> public ===================================
# composeApp/src/androidMain/.../LowLevelLlmUtil.android.kt imports LiteRtLmJni
# directly, which only works if it's public. (Conversation.kt's tool_response
# fix is committed as a real submodule modification, so no patching there.)

JNI_KT="${LITERTLM_DIR}/kotlin/java/com/google/ai/edge/litertlm/LiteRtLmJni.kt"

cleanup() {
    if [ -f "${JNI_KT}.bak" ]; then
        echo "Restoring original LiteRtLmJni.kt..."
        mv -f "${JNI_KT}.bak" "${JNI_KT}"
    fi
}
trap cleanup EXIT

if grep -q "internal object LiteRtLmJni" "${JNI_KT}"; then
    echo "Patching LiteRtLmJni internal -> public..."
    cp "${JNI_KT}" "${JNI_KT}.bak"
    if [[ "${OSTYPE}" == "darwin"* ]]; then
        sed -i '' 's/internal object LiteRtLmJni/public object LiteRtLmJni/g' "${JNI_KT}"
    else
        sed -i 's/internal object LiteRtLmJni/public object LiteRtLmJni/g' "${JNI_KT}"
    fi
fi

# === Build native + Kotlin per ABI ===========================================

cd "${LITERTLM_DIR}"

# Per-ABI native build. The 16 KB-page linkopt is required for Android 15+
# devices on 16 KB page-size kernels; the prebuilt accelerators in
# prebuilt/android_arm64/ already ship 16 KB-aligned, so doing the same here
# means the whole AAR is uniformly aligned.
for abi in "${ABIS[@]}"; do
    config=$(abi_to_config "${abi}")
    echo ""
    echo "=== bazel build (${abi} / ${config}) ========================"
    bazel build -c opt \
        --config="${config}" \
        --linkopt=-Wl,-z,max-page-size=16384 \
        //kotlin/java/com/google/ai/edge/litertlm/jni:litertlm_jni
done

echo ""
echo "=== bazel build (Kotlin classes) ============================"
# Pick any ABI for the Kotlin build; the resulting .jar is platform-agnostic.
first_config=$(abi_to_config "${ABIS[0]}")
bazel build -c opt \
    --config="${first_config}" \
    --linkopt=-Wl,-z,max-page-size=16384 \
    //kotlin/java/com/google/ai/edge/litertlm:litertlm-android_kt

KOTLIN_JAR="${LITERTLM_DIR}/bazel-bin/kotlin/java/com/google/ai/edge/litertlm/litertlm-android_kt.jar"
JNI_SO="${LITERTLM_DIR}/bazel-bin/kotlin/java/com/google/ai/edge/litertlm/jni/liblitertlm_jni.so"

if [ ! -f "${KOTLIN_JAR}" ] || [ ! -f "${JNI_SO}" ]; then
    echo "❌ Expected build outputs missing."
    exit 1
fi

# Stripping cuts the .so roughly in half by removing debug info. Skipping is
# also fine but bloats the AAR by ~30 MB.
STRIP="${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip"
if [ ! -x "${STRIP}" ]; then
    # macOS hosts use a different prebuilt subdir.
    STRIP="${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/darwin-x86_64/bin/llvm-strip"
fi

# === Assemble AAR ============================================================

AAR_STAGE="${OUTPUT_DIR}/aar"
rm -rf "${AAR_STAGE}"
mkdir -p "${AAR_STAGE}/classes"

echo ""
echo "=== Assembling AAR =========================================="

# 1. Kotlin classes -> classes.jar
unzip -q -o "${KOTLIN_JAR}" -d "${AAR_STAGE}/classes"
find "${AAR_STAGE}/classes" -name "*.so" -delete 2>/dev/null || true
(cd "${AAR_STAGE}/classes" && jar cf "${AAR_STAGE}/classes.jar" .)

# 2. Native libs per ABI: our JNI .so + the prebuilt constraint provider that
#    it dynamically depends on. Strip if we can.
for abi in "${ABIS[@]}"; do
    prebuilt_dir="${LITERTLM_DIR}/prebuilt/$(abi_to_prebuilt_dir "${abi}")"
    abi_out="${AAR_STAGE}/jni/${abi}"
    mkdir -p "${abi_out}"

    # We may have rebuilt for multiple ABIs; bazel-bin always reflects the
    # most recent --config, so rebuild this ABI's .so right before copying.
    config=$(abi_to_config "${abi}")
    if [ "${#ABIS[@]}" -gt 1 ]; then
        bazel build -c opt \
            --config="${config}" \
            --linkopt=-Wl,-z,max-page-size=16384 \
            //kotlin/java/com/google/ai/edge/litertlm/jni:litertlm_jni > /dev/null
    fi

    cp "${JNI_SO}" "${abi_out}/liblitertlm_jni.so"
    if [ -f "${prebuilt_dir}/libGemmaModelConstraintProvider.so" ]; then
        cp "${prebuilt_dir}/libGemmaModelConstraintProvider.so" "${abi_out}/"
    else
        echo "⚠️  No libGemmaModelConstraintProvider.so for ${abi}, constrained decoding will be unavailable."
    fi

    # The GPU accelerator and samplers are dlopen'd at engine-create time, not
    # statically linked into the JNI .so (default_static_gpu_accelerator is an
    # empty stub in the OSS build). Bundle the prebuilts so CompiledModel::Create
    # can find them under the app's /lib dir.
    #
    # They reference LiteRt* C-API symbols (LiteRtCreateAccelerator, ...) that our
    # monolithic JNI exports but the OSS prebuilts have no DT_NEEDED for. Since the
    # accelerators are dlopen'd RTLD_LOCAL, those symbols won't resolve from the
    # System.loadLibrary'd JNI unless we add it as an explicit NEEDED. patchelf the
    # accelerators to depend on liblitertlm_jni.so so the dependency-chain lookup
    # resolves them against the already-loaded JNI.
    for accel in libLiteRtGpuAccelerator.so \
                 libLiteRtOpenClAccelerator.so \
                 libLiteRtTopKOpenClSampler.so \
                 libLiteRtTopKWebGpuSampler.so \
                 libLiteRtWebGpuAccelerator.so; do
        if [ -f "${prebuilt_dir}/${accel}" ]; then
            cp "${prebuilt_dir}/${accel}" "${abi_out}/"
            patchelf --add-needed liblitertlm_jni.so "${abi_out}/${accel}"
        else
            echo "⚠️  No ${accel} for ${abi}."
        fi
    done

    if [ -x "${STRIP}" ]; then
        "${STRIP}" --strip-unneeded "${abi_out}/liblitertlm_jni.so" 2>/dev/null || true
    fi
done

# 3. Manifest + R.txt (mirrors the Maven AAR's structure).
cat > "${AAR_STAGE}/AndroidManifest.xml" <<'EOF'
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="com.google.ai.edge.litertlm">
    <application>
        <uses-native-library android:name="libvndksupport.so" android:required="false"/>
        <uses-native-library android:name="libOpenCL.so" android:required="false"/>
    </application>
</manifest>
EOF
touch "${AAR_STAGE}/R.txt"

# 4. License files (best-effort).
[ -f "${LITERTLM_DIR}/LICENSE" ] && cp "${LITERTLM_DIR}/LICENSE" "${AAR_STAGE}/LICENSE"

# 5. Zip it. Native libs MUST be stored uncompressed (-0) so Android's linker
#    can mmap them directly without staging through the dalvik cache (and so
#    16 KB ELF alignment translates into 16 KB on-disk alignment).
rm -f "${FINAL_AAR}"
(
    cd "${AAR_STAGE}"
    zip -q "${FINAL_AAR}" AndroidManifest.xml classes.jar R.txt
    [ -f LICENSE ] && zip -q "${FINAL_AAR}" LICENSE
    zip -q -0 -r "${FINAL_AAR}" jni/
)

# === Verify ==================================================================

echo ""
echo "=== Verifying AAR ==========================================="
if zipinfo "${FINAL_AAR}" | grep "\.so" | grep -q "defN"; then
    echo "❌ Some .so entries are compressed. Android won't be able to mmap them."
    exit 1
fi
echo "✅ All .so entries stored uncompressed."

# Confirm 16 KB alignment in the actual archived .so files.
verify_dir="${OUTPUT_DIR}/verify"
rm -rf "${verify_dir}"
mkdir -p "${verify_dir}"
unzip -q -o "${FINAL_AAR}" "jni/*" -d "${verify_dir}"

READELF="${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
if [ ! -x "${READELF}" ]; then
    READELF="${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/darwin-x86_64/bin/llvm-readelf"
fi

if [ -x "${READELF}" ]; then
    misaligned=0
    while IFS= read -r so; do
        align_hex=$("${READELF}" -l "${so}" | awk '/LOAD/ {print $NF; exit}')
        align_dec=$((align_hex))
        if [ "${align_dec}" -lt 16384 ]; then
            echo "❌ ${so}: ELF segment alignment is ${align_hex} (< 16 KB)"
            misaligned=1
        else
            echo "✅ ${so}: ELF segment alignment is ${align_hex}"
        fi
    done < <(find "${verify_dir}" -name "*.so")
    if [ ${misaligned} -ne 0 ]; then
        exit 1
    fi
else
    echo "(skipping readelf alignment check — couldn't find llvm-readelf)"
fi

echo ""
echo "=== Final AAR contents ======================================"
unzip -l "${FINAL_AAR}"
echo ""
echo "=== Done ===================================================="
echo "Output: ${FINAL_AAR}"
