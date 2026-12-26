# android/

`BloodActivity.kt` — Blood-RNA shell v0.1, live in Steven's CodeAssist
project my-app (`com.example.myapp.blood.BloodActivity`) since
2026-12-26. Diagnostics clean, `assemble:app:debug` BUILD SUCCESSFUL
in 6.0 s on the tablet, signed APK produced.

Editor for .blood source, Run/Check/Info, output pane, source saved
to app storage. Run invokes `libblood.so` from nativeLibraryDir once
Blood-DNA packages the android-arm64 compiler into
`jniLibs/arm64-v8a/`; until then it reports the missing binary
plainly. Manifest carries `extractNativeLibs="true"` and a second
launcher entry labeled Blood. Nothing else in my-app was touched.
