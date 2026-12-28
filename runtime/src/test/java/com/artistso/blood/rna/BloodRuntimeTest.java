package com.artistso.blood.rna;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

public final class BloodRuntimeTest {
    private static int passed;
    public static void main(String[] args) throws Exception {
        if (args.length != 0) {
            if ("flood".equals(args[0])) {
                byte[] buf = new byte[4096]; Arrays.fill(buf, (byte) 'x');
                for (int i = 0; i < 128; i++) System.out.write(buf);
                System.err.println("stderr after flood");
                System.exit(7);
            }
            if ("sleep".equals(args[0])) { Thread.sleep(30_000); return; }
            if ("ok".equals(args[0])) {
                System.out.println("hello"); System.err.println("stderr"); return;
            }
        }
        Path dir = Files.createTempDirectory("blood-rna-test-");
        try {
            File executable = dir.resolve(BloodRuntime.PROGRAM_FILE).toFile();
            byte[] elf = elfFixture();
            Files.write(executable.toPath(), elf);
            check(executable.setExecutable(true), "fixture chmod");

            String manifest = manifest(elf);
            BloodRuntime.Artifact valid = verify(dir, manifest, 28, "arm64-v8a");
            check(valid.executable.equals(executable.getCanonicalFile())
                    && valid.compiler.equals("0.0.24") && valid.minApi == 28, "accept exact DNA v1");
            reject(() -> verify(dir, manifest, 27, "arm64-v8a"), "API below 28");
            reject(() -> verify(dir, manifest, 28, "x86_64"), "unsupported ABI");
            reject(() -> verify(dir, manifest.replace("compiler=0.0.24", "compiler=0.0.25"), 28, "arm64-v8a"), "unsupported compiler pin");
            reject(() -> verify(dir, manifest.replace("android-pie", "android-library"), 28, "arm64-v8a"),
                    "wrong artifact kind");
            reject(() -> verify(dir, manifest.replace("libblood_program.so", "../evil"), 28, "arm64-v8a"),
                    "path traversal");
            reject(() -> verify(dir, manifest + "file=libblood_program.so\n", 28, "arm64-v8a"), "duplicate key");
            reject(() -> verify(dir, manifest + "unknown=x\n", 28, "arm64-v8a"), "unknown key");
            reject(() -> verify(dir, manifest.replace("min_api=28\n", ""), 28, "arm64-v8a"), "missing key");
            reject(() -> verify(dir, manifest.replace("sha256=", "sha256=0"), 28, "arm64-v8a"), "bad digest format");
            reject(() -> verify(dir, manifest + repeat('x', 5000), 28, "arm64-v8a"), "oversized manifest");
            reject(() -> BloodRuntime.verify(dir.toFile(), new ByteArrayInputStream(new byte[]{(byte)0xff}),
                    28, new String[]{"arm64-v8a"}), "invalid UTF-8");

            byte[] wrongAbi = elf.clone(); wrongAbi[18] = 62;
            Files.write(executable.toPath(), wrongAbi);
            reject(() -> verify(dir, manifest, 28, "arm64-v8a"), "SHA mismatch");
            reject(() -> verify(dir, manifest(wrongAbi), 28, "arm64-v8a"), "wrong ELF machine");
            reject(() -> BloodRuntime.runPackaged(valid, dir.toFile()), "post-validation artifact mutation");

            byte[] wrongLinker = elf.clone(); wrongLinker[176] = 'X';
            Files.write(executable.toPath(), wrongLinker);
            reject(() -> verify(dir, manifest(wrongLinker), 28, "arm64-v8a"), "wrong ELF interpreter");
            byte[] badEntry = elf.clone(); ByteBuffer.wrap(badEntry).order(ByteOrder.LITTLE_ENDIAN).putLong(24, 99999);
            Files.write(executable.toPath(), badEntry);
            reject(() -> verify(dir, manifest(badEntry), 28, "arm64-v8a"), "entry not executable");
            // Regression fixtures use internally consistent hashes. They exercise
            // bounds rather than failing early for malformed metadata.
            List<String> acceptedMalformed = new ArrayList<>();
            byte[] fileszExceedsMemsz = elf.clone();
            ByteBuffer.wrap(fileszExceedsMemsz).order(ByteOrder.LITTLE_ENDIAN).putLong(160, 300);
            checkMalformed(dir, executable, fileszExceedsMemsz, "PT_LOAD filesz > memsz", acceptedMalformed);

            byte[] bssEntry = elf.clone();
            ByteBuffer.wrap(bssEntry).order(ByteOrder.LITTLE_ENDIAN).putLong(152, 200);
            checkMalformed(dir, executable, bssEntry, "entry in zero-fill PT_LOAD", acceptedMalformed);

            byte[] truncatedLoad = elf.clone();
            ByteBuffer.wrap(truncatedLoad).order(ByteOrder.LITTLE_ENDIAN).putLong(128, 100);
            checkMalformed(dir, executable, truncatedLoad, "truncated PT_LOAD file extent", acceptedMalformed);

            byte[] negativeOffset = elf.clone();
            ByteBuffer.wrap(negativeOffset).order(ByteOrder.LITTLE_ENDIAN).putLong(128, -1);
            checkMalformed(dir, executable, negativeOffset, "unrepresentable PT_LOAD file offset", acceptedMalformed);

            byte[] nonExecutableLoad = elf.clone();
            ByteBuffer nonExecHeaders = ByteBuffer.wrap(nonExecutableLoad).order(ByteOrder.LITTLE_ENDIAN);
            nonExecHeaders.putShort(56, (short)3).putLong(72, 232)
                    .putInt(176, 1).putInt(180, 4).putLong(184, 0)
                    .putLong(192, 4096).putLong(208, 2).putLong(216, 1);
            byte[] linker = "/system/bin/linker64".getBytes(StandardCharsets.US_ASCII);
            System.arraycopy(linker, 0, nonExecutableLoad, 232, linker.length);
            checkMalformed(dir, executable, nonExecutableLoad, "invalid non-executable PT_LOAD", acceptedMalformed);

            // All segment types, not just PT_LOAD/PT_INTERP, have bounded
            // on-disk extents, including zero-length segments at EOF.
            byte[] noteAtEof = thirdHeaderFixture(elf, 4, elf.length, 0);
            Files.write(executable.toPath(), noteAtEof);
            check(verify(dir, manifest(noteAtEof), 28, "arm64-v8a") != null, "valid empty PT_NOTE at EOF");
            checkMalformed(dir, executable, thirdHeaderFixture(elf, 4, elf.length + 1L, 0),
                    "empty PT_NOTE beyond EOF", acceptedMalformed);
            checkMalformed(dir, executable, thirdHeaderFixture(elf, 0, elf.length + 1L, 0),
                    "empty PT_NULL beyond EOF", acceptedMalformed);
            checkMalformed(dir, executable, thirdHeaderFixture(elf, 4, elf.length - 1L, 2),
                    "truncated PT_NOTE", acceptedMalformed);
            checkMalformed(dir, executable, thirdHeaderFixture(elf, 4, -1L, 0),
                    "unsigned PT_NOTE offset beyond signed range", acceptedMalformed);
            checkMalformed(dir, executable, thirdHeaderFixture(elf, 4, 0, -1L),
                    "unsigned PT_NOTE file size beyond signed range", acceptedMalformed);
            checkMalformed(dir, executable, thirdHeaderFixture(elf, 3, 232, 21),
                    "duplicate correct PT_INTERP", acceptedMalformed);

            byte[] hugeUnsignedEntry = elf.clone();
            ByteBuffer.wrap(hugeUnsignedEntry).order(ByteOrder.LITTLE_ENDIAN).putLong(24, Long.MIN_VALUE);
            checkMalformed(dir, executable, hugeUnsignedEntry, "entry outside signed-safe range", acceptedMalformed);
            byte[] hugeUnsignedAddress = elf.clone();
            ByteBuffer.wrap(hugeUnsignedAddress).order(ByteOrder.LITTLE_ENDIAN).putLong(136, Long.MIN_VALUE);
            checkMalformed(dir, executable, hugeUnsignedAddress, "PT_LOAD address outside signed-safe range", acceptedMalformed);
            byte[] hugeUnsignedMemsz = elf.clone();
            ByteBuffer.wrap(hugeUnsignedMemsz).order(ByteOrder.LITTLE_ENDIAN).putLong(160, Long.MIN_VALUE);
            checkMalformed(dir, executable, hugeUnsignedMemsz, "PT_LOAD memsz outside signed-safe range", acceptedMalformed);

            byte[] excessiveHeaders = Arrays.copyOf(elf, 64 + 1025 * 56);
            ByteBuffer.wrap(excessiveHeaders).order(ByteOrder.LITTLE_ENDIAN).putShort(56, (short)1025);
            checkMalformed(dir, executable, excessiveHeaders, "more than 1024 program headers", acceptedMalformed);

            byte[] atSizeCap = Arrays.copyOf(elf, 16 * 1024 * 1024);
            Files.write(executable.toPath(), atSizeCap);
            check(verify(dir, manifest(atSizeCap), 28, "arm64-v8a") != null, "allow exactly 16 MiB");
            byte[] oversized = Arrays.copyOf(elf, 16 * 1024 * 1024 + 1);
            checkMalformed(dir, executable, oversized, "artifact exceeds 16 MiB", acceptedMalformed);

            check(acceptedMalformed.isEmpty(), "Accepted invalid v1 ELF/artifact: " + acceptedMalformed);
            Files.write(executable.toPath(), elf);
            check(executable.setExecutable(false), "fixture remove executable bit");
            reject(() -> verify(dir, manifest, 28, "arm64-v8a"), "not executable");
            check(executable.setExecutable(true), "fixture restore executable");
            Files.delete(executable.toPath());
            reject(() -> verify(dir, manifest, 28, "arm64-v8a"), "missing packaged executable");
            Path outside = Files.write(dir.resolve("outside"), elf);
            check(outside.toFile().setExecutable(true), "fixture executable target");
            Files.createSymbolicLink(executable.toPath(), outside);
            reject(() -> verify(dir, manifest, 28, "arm64-v8a"), "symlink executable");

            BloodRuntime.RunResult ok = BloodRuntime.runCommand(child("ok"), dir.toFile(), 5000, 4096);
            check(ok.exitCode == 0 && !ok.timedOut && !ok.outputTruncated && !ok.outputIncomplete
                    && ok.terminated && ok.output.contains("hello") && ok.output.contains("stderr"), "captures both streams");
            BloodRuntime.RunResult flood = BloodRuntime.runCommand(child("flood"), dir.toFile(), 5000, 4096);
            check(flood.exitCode == 7 && !flood.timedOut && flood.outputTruncated
                    && flood.terminated && flood.output.length() == 4096, "bounded output drains without deadlock");
            long start = System.nanoTime();
            BloodRuntime.RunResult timeout = BloodRuntime.runCommand(child("sleep"), dir.toFile(), 150, 4096);
            check(timeout.timedOut && timeout.terminated && timeout.exitCode == -1
                    && (System.nanoTime() - start) / 1_000_000 < 5000, "timed-out process terminated");
            reject(() -> BloodRuntime.checkSource(dir.toFile(), dir.toFile(), new File(dir.toFile(), "main.blood")),
                    "missing packaged compiler");
            System.out.println("BloodRuntime: " + passed + " checks passed");
        } finally {
            Files.walk(dir).sorted(Comparator.reverseOrder()).forEach(path -> {
                try { Files.deleteIfExists(path); } catch (IOException e) { throw new UncheckedIOException(e); }
            });
        }
    }
    private static List<String> child(String mode) {
        // The working directory is intentionally independent of the test classpath.
        String classpath = new File(System.getProperty("java.class.path")).getAbsolutePath();
        return Arrays.asList(new File(System.getProperty("java.home"), "bin/java").getAbsolutePath(),
                "-cp", classpath, BloodRuntimeTest.class.getName(), mode);
    }
    private static BloodRuntime.Artifact verify(Path dir, String manifest, int api, String abi) throws IOException {
        return BloodRuntime.verify(dir.toFile(), new ByteArrayInputStream(manifest.getBytes(StandardCharsets.UTF_8)),
                api, new String[]{abi});
    }
    private static byte[] thirdHeaderFixture(byte[] original, int type, long offset, long fileSize) {
        byte[] bytes = original.clone();
        // Extend the program header table to three entries; move the original
        // interpreter string beyond that new third entry.
        Arrays.fill(bytes, 176, 232, (byte)0);
        ByteBuffer b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort(56, (short)3).putLong(72, 232).putInt(176, type)
                .putLong(184, offset).putLong(208, fileSize);
        byte[] linker = "/system/bin/linker64".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(linker, 0, bytes, 232, linker.length);
        return bytes;
    }
    private static void checkMalformed(Path dir, File file, byte[] data, String name,
                                       List<String> accepted) throws Exception {
        Files.write(file.toPath(), data);
        try {
            verify(dir, manifest(data), 28, "arm64-v8a");
            accepted.add(name);
        } catch (BloodRuntime.RejectedArtifact expected) {
            passed++;
        }
    }
    private static String manifest(byte[] bytes) throws Exception {
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) hex.append(String.format("%02x", b & 255));
        return "schema=plasma-dna-artifact-v1\nkind=android-pie\nabi=arm64-v8a\nmin_api=28\n"
                + "file=libblood_program.so\nsha256=" + hex + "\ncompiler=0.0.24\n";
    }
    private static byte[] elfFixture() {
        // Synthetic header fixture for validation only; intentionally not executed.
        ByteBuffer b = ByteBuffer.allocate(512).order(ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[]{0x7f, 'E', 'L', 'F', 2, 1, 1});
        b.putShort(16, (short)3).putShort(18, (short)183).putInt(20, 1)
                .putLong(24, 256).putLong(32, 64).putShort(52, (short)64)
                .putShort(54, (short)56).putShort(56, (short)2);
        byte[] interp = "/system/bin/linker64".getBytes(StandardCharsets.US_ASCII);
        // Program header one: PT_INTERP. Null terminator is zero-initialized.
        b.putInt(64, 3).putLong(72, 176).putLong(96, interp.length+1);
        // Program header two: executable PT_LOAD segment including the entry.
        b.putInt(120, 1).putInt(124, 5).putLong(128, 0).putLong(136, 0)
                .putLong(152, 512).putLong(160, 512);
        System.arraycopy(interp, 0, b.array(), 176, interp.length);
        return b.array();
    }
    private static String repeat(char c, int n) { char[] a = new char[n]; Arrays.fill(a, c); return new String(a); }
    private static void check(boolean value, String name) {
        if (!value) throw new AssertionError(name);
        passed++;
    }
    private interface Attempt { void run() throws Exception; }
    private static void reject(Attempt attempt, String name) throws Exception {
        try { attempt.run(); throw new AssertionError("Accepted " + name); }
        catch (BloodRuntime.RejectedArtifact expected) { passed++; }
    }
}
