# Troubleshooting Guide

Common issues and solutions for ZAMDAI Mobile development.

## 🔧 Build Issues

### Metro Bundler Won't Start

**Symptoms:**
```
error: EADDRINUSE: address already in use :::8081
```

**Solutions:**

1. **Kill existing Metro process:**
```bash
# macOS/Linux
lsof -ti:8081 | xargs kill -9

# Windows PowerShell
Get-Process -Id (Get-NetTCPConnection -LocalPort 8081).OwningProcess | Stop-Process

# Or simply:
npx react-native start --reset-cache
```

2. **Reset Metro cache:**
```bash
npm start -- --reset-cache
```

3. **Clean everything:**
```bash
# Clean npm
rm -rf node_modules
npm install --legacy-peer-deps

# Clean Metro
watchman watch-del-all  # macOS only
rm -rf $TMPDIR/metro-*
rm -rf $TMPDIR/haste-*
```

---

### Gradle Build Failures

**Symptoms:**
```
> Task :app:mergeDebugResources FAILED
Could not resolve all files for configuration ':app:debugRuntimeClasspath'
```

**Solutions:**

1. **Clean Gradle cache:**
```bash
cd android
./gradlew clean
./gradlew cleanBuildCache
cd ..
```

2. **Clear Gradle caches completely:**
```bash
cd android
rm -rf .gradle
rm -rf app/build
rm -rf build
./gradlew clean
cd ..
```

3. **Fix Gradle daemon issues:**
```bash
cd android
./gradlew --stop
./gradlew build --refresh-dependencies
cd ..
```

4. **Check Java version:**
```bash
java -version  # Should be 17+
```

If wrong version:
```bash
# macOS
export JAVA_HOME=$(/usr/libexec/java_home -v 17)

# Linux
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
```

---

### "Could not find or load main class" Error

**Symptoms:**
```
Error: Could not find or load main class org.gradle.wrapper.GradleWrapperMain
```

**Solution:**
```bash
cd android
# Download gradle wrapper
gradle wrapper
# Or manually fix permissions
chmod +x gradlew
cd ..
```

---

### NDK/CMake Build Errors

**Symptoms:**
```
NDK is not installed
CMake not found
```

**Solution:**

1. Open Android Studio
2. Go to: Tools → SDK Manager → SDK Tools
3. Install:
   - NDK (Side by side)
   - CMake
4. Add to `local.properties`:
```properties
ndk.dir=/Users/YOUR_USERNAME/Library/Android/sdk/ndk/26.1.10909125
cmake.dir=/Users/YOUR_USERNAME/Library/Android/sdk/cmake/3.22.1
```

---

## 📱 Device & Emulator Issues

### No Devices Found

**Symptoms:**
```
error: no devices/emulators found
```

**Solutions:**

1. **Check ADB connection:**
```bash
adb devices
# Should show:
# List of devices attached
# emulator-5554	device
```

2. **Restart ADB:**
```bash
adb kill-server
adb start-server
adb devices
```

3. **For physical device:**
   - Enable USB Debugging in Developer Options
   - Accept USB debugging prompt on device
   - Try different USB cable/port
   - Check USB connection mode (should be "File Transfer" or "PTP")

4. **For emulator:**
```bash
# List available AVDs
emulator -list-avds

# Start specific AVD
emulator -avd Pixel_6_API_34 &

# Or from Android Studio:
# Tools → Device Manager → Play button
```

---

### Emulator is Slow

**Solutions:**

1. **Enable hardware acceleration:**
   - **Intel:** Ensure Intel HAXM is installed
   - **AMD:** Ensure Windows Hypervisor Platform is enabled
   - Check in BIOS: VT-x/AMD-V is enabled

2. **Allocate more resources:**
   - Edit AVD in Device Manager
   - Increase RAM: 4GB → 8GB
   - Increase Internal Storage: 2GB → 8GB
   - Increase SD Card: 100MB → 512MB

3. **Use x86_64 image (not ARM):**
   - System Image: x86_64 (Intel/AMD compatible)
   - Graphics: Hardware - GLES 2.0

4. **Close other apps:**
   - Android Studio uses significant RAM
   - Close unnecessary browser tabs
   - Disable antivirus real-time scanning temporarily

---

### App Crashes on Launch

**Symptoms:**
App immediately closes after opening, no error message.

**Debug Steps:**

1. **Check logcat:**
```bash
adb logcat | grep -i "zamdai"
# or
adb logcat *:E  # Only errors
```

2. **Clear app data:**
```bash
adb shell pm clear ai.zamdai.dev
```

3. **Reinstall:**
```bash
npm run android
```

4. **Check for missing permissions:**
   - Look for `SecurityException` in logs
   - Add required permissions to `AndroidManifest.xml`

---

## 🎨 UI/Rendering Issues

### White Screen on Launch

**Causes:**
- JS bundle not loaded
- Uncaught exception in root component
- Metro connection failed

**Solutions:**

1. **Reload JS:**
   - Shake device (physical) or Ctrl+M (emulator)
   - Tap "Reload"

2. **Check Metro connection:**
```bash
adb reverse tcp:8081 tcp:8081
```

3. **Clear app cache:**
```bash
# In-app
# Settings → Clear Cache

# Or via adb
adb shell pm clear ai.zamdai.dev
```

4. **Check for JS errors:**
```bash
npx react-native log-android
```

---

### Fonts Not Loading

**Symptoms:**
Text appears in default system font instead of Geist.

**Solutions:**

1. **Link fonts (should be automatic):**
```bash
npx react-native-asset
```

2. **Manual link (if above fails):**
```bash
# Check fonts are in assets/fonts/geist/
ls -la assets/fonts/geist/

# Rebuild
npm run android
```

3. **Check font names in code:**
```typescript
// Should be:
fontFamily: 'Geist-Regular'  // ✅
// NOT:
fontFamily: 'Geist'  // ❌
```

---

### Icons Not Showing

**Solutions:**

1. **Clear Metro cache:**
```bash
npm start -- --reset-cache
```

2. **Rebuild native:**
```bash
cd android
./gradlew clean
cd ..
npm run android
```

---

## 🤖 AI Model Issues

### Model Download Fails

**Symptoms:**
```
Error: Failed to download model
Network error
```

**Solutions:**

1. **Check storage space:**
```bash
adb shell df -h /data/data/ai.zamdai.dev
```

2. **Check internet connection:**
   - Try on WiFi instead of mobile data
   - Disable VPN temporarily
   - Check firewall settings

3. **Manually place model:**
```bash
# Download model to computer
# Then push to device:
adb push model.gguf /sdcard/Download/
# In-app: Import from Downloads folder
```

---

### Model Inference Crashes

**Symptoms:**
App crashes or freezes during AI response generation.

**Solutions:**

1. **Check model size vs RAM:**
   - 3B model: 2GB RAM minimum
   - 7B model: 4GB RAM minimum
   - 13B+ model: 8GB RAM minimum

2. **Use smaller quantization:**
   - Q4_K_M (4-bit) instead of Q8_0 (8-bit)
   - Smaller models run more reliably

3. **Check logcat for errors:**
```bash
adb logcat | grep -i "llama\|inference"
```

4. **Clear model cache:**
```bash
# In-app
# Settings → Models → Remove model → Re-download
```

---

### Slow Inference Speed

**Expected speeds:**
- 3B Q4: ~10-20 tokens/sec (mid-range phone)
- 7B Q4: ~5-10 tokens/sec (high-end phone)
- 13B Q4: ~2-5 tokens/sec (flagship phone)

**Optimization:**

1. **Use quantized models:**
   - Q4_K_M recommended for best speed/quality ratio
   - Q2 for maximum speed (quality loss)

2. **Reduce context length:**
```typescript
// In settings
maxContextLength: 2048  // Instead of 4096
```

3. **Close other apps:**
   - Free up RAM
   - Prevent thermal throttling

4. **Enable GPU acceleration (if supported):**
```typescript
// Check if device supports
const gpuAvailable = await LlamaModule.isGPUAvailable();
```

---

## 🔧 Development Environment

### TypeScript Errors

**Symptoms:**
```
error TS2307: Cannot find module '@zamdai/design'
```

**Solutions:**

1. **Install dependencies:**
```bash
npm install --legacy-peer-deps
```

2. **Clear TS cache:**
```bash
rm -rf node_modules/.cache
npx tsc --build --clean
```

3. **Restart TS server:**
   - VS Code: `Cmd+Shift+P` → "TypeScript: Restart TS Server"

---

### ESLint Errors

**Common issues:**

1. **"Parsing error: Cannot find module '@babel/core'"**
```bash
npm install --save-dev @babel/core @babel/preset-env
```

2. **"Definition for rule 'X' was not found"**
```bash
npm install --save-dev eslint-plugin-X
```

3. **Too many warnings slowing editor:**
```javascript
// .eslintrc.js
module.exports = {
  // ... other config
  rules: {
    // Disable non-critical rules during development
    'no-console': 'off',
    'react-hooks/exhaustive-deps': 'warn',
  }
};
```

---

### React Native Version Mismatch

**Symptoms:**
```
Error: Requiring module "X" which is not registered
```

**Solutions:**

1. **Clear everything:**
```bash
# Remove
rm -rf node_modules
rm -rf android/app/build
rm -rf android/build
rm -rf $TMPDIR/metro-*
rm -rf $TMPDIR/haste-*

# Reinstall
npm install --legacy-peer-deps

# Rebuild
npm run android
```

2. **Check versions match:**
```bash
# Check package.json vs lock file
npm ls react-native
```

---

## 📦 Dependency Issues

### Peer Dependency Conflicts

**Symptoms:**
```
npm ERR! Could not resolve dependency:
npm ERR! peer react-native@"X" from package@version
```

**Solution:**
```bash
# Always use legacy peer deps flag
npm install --legacy-peer-deps

# Or add to .npmrc
echo "legacy-peer-deps=true" > .npmrc
```

---

### Patch Package Issues

**Symptoms:**
```
Patch file not applied
Warning: patch-package detected a patch file version mismatch
```

**Solutions:**

1. **Regenerate patches:**
```bash
# Make changes to node_modules/PACKAGE
npx patch-package PACKAGE

# Or reinstall and patch
rm -rf node_modules
npm install --legacy-peer-deps
npm run postinstall
```

2. **Check patch files exist:**
```bash
ls -la patches/
```

---

## 🔍 Debugging Tools

### Enable Flipper

1. **Install Flipper:**
   - Download from: https://fbflipper.com/

2. **Enable in app:**
```bash
# Debug builds have Flipper enabled by default
npm run android
```

3. **Connect:**
   - Open Flipper
   - App should appear in device list
   - Enable plugins: Logs, Network, Databases

---

### Chrome DevTools

1. **Open dev menu:**
   - Shake device (physical)
   - Ctrl+M (emulator)

2. **Select "Debug"**
   - Opens Chrome tab
   - Access Console, Network, etc.

---

### React DevTools

```bash
# Install standalone
npm install -g react-devtools

# Run
react-devtools

# In-app dev menu
# Select "Show React DevTools"
```

---

## 📊 Performance Profiling

### Identify Slow Components

1. **Enable Performance Monitor:**
   - Dev Menu → "Perf Monitor"

2. **Use React DevTools Profiler:**
   - Record interaction
   - Analyze render times
   - Find unnecessary re-renders

3. **Check for memory leaks:**
   - Android Studio Profiler
   - Monitor memory over time
   - Check for growing objects

---

## 🆘 Still Stuck?

### Gather Debug Info

```bash
# System info
npx react-native info

# Device info
adb shell getprop | grep "ro.build"

# Full logs
adb logcat > logcat.txt  # Let run for 30 seconds
```

### Create Issue

Include:
1. ZAMDAI version
2. Device/Emulator specs
3. Android version
4. Node version
5. Java version
6. Full error message
7. Steps to reproduce
8. logcat.txt file

### Community Help

- **GitHub Issues:** https://github.com/YOUR_USERNAME/zamdai-mobile/issues
- **Discussions:** https://github.com/YOUR_USERNAME/zamdai-mobile/discussions
- **Discord:** [Your Discord server]

---

## 🔄 Reset Everything (Nuclear Option)

If all else fails:

```bash
#!/bin/bash
# nuclear-reset.sh - Complete clean slate

echo "🧹 Cleaning everything..."

# 1. Clean npm
rm -rf node_modules
rm package-lock.json

# 2. Clean Metro
watchman watch-del-all || echo "Watchman not installed"
rm -rf $TMPDIR/metro-*
rm -rf $TMPDIR/haste-*
rm -rf $TMPDIR/react-*

# 3. Clean Android
cd android
rm -rf .gradle
rm -rf app/build
rm -rf build
./gradlew clean
cd ..

# 4. Clean app data on device
adb shell pm clear ai.zamdai.dev

# 5. Reinstall
echo "📦 Reinstalling..."
npm install --legacy-peer-deps

# 6. Rebuild
echo "🔨 Building..."
npm run android

echo "✅ Nuclear reset complete!"
```

Save as `nuclear-reset.sh`, make executable:
```bash
chmod +x nuclear-reset.sh
./nuclear-reset.sh
```

---

**Last Updated:** 2026-01-XX
