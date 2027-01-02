# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2027 Dennis Godowsky
#
# What R8 must leave alone in the Play Edition's release (app/build.gradle.kts turns R8 on
# for that build only; why is in docs/DECISIONS.md, "Ready for Play"). Everything not named
# here may be removed when unused, rewritten and renamed.
# scripts/check-play-bundle.py looks at a built bundle and fails when a name that native
# code asks for is gone.

# A crash note the app keeps for you (CrashLog.kt) stays readable: file and line survive,
# and the release's mapping.txt turns the short names back into the real ones.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# The app's own native code (src/main/cpp/jni.cpp) is reached by these names, and calls
# back into Sink.piece by name.
-keep class org.catetech.phosphor.u.engine.LlamaNative { *; }
-keep interface org.catetech.phosphor.u.engine.LlamaNative$Sink { *; }
-keep class org.catetech.phosphor.u.pixel.SpriteNative { *; }

# sherpa-onnx (the voice) and LiteRT-LM (the second engine): their native libraries read
# fields and call methods of these classes by name, and neither library ships rules.
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keep class com.google.ai.edge.litertlm.** { *; }

# Bouncy Castle needs no rule, and is most of what R8 removes. The locked backup calls its
# Argon2 directly. PdfBox-Android uses it only for a PDF locked to a certificate, which
# Phosphor U can't open in either edition (it has no certificate to offer: data/PdfText.kt);
# a PDF locked with a password is opened with the phone's own AES. PdfBox-Android brings its
# own rules for the rest.

# Named by the libraries, and not on a phone. Neither is used: Phosphor U reads a PDF's text,
# not its JPEG 2000 pictures, and never asks a directory server for a certificate.
-dontwarn com.gemalto.jp2.JP2Decoder
-dontwarn javax.naming.**
