package io.github.vladislavsidorovich.deltaverification;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DeltaVerificationTablesExtractionTest {

    @Test
    void extractsSpecialCharacterAndCrcFixtures(@TempDir Path tempDir) throws IOException {
        Path escaped = DeltaVerificationTables.extractTable("data-reader-escaped-chars", tempDir);
        assertTrue(Files.isDirectory(escaped.resolve("_delta_log")));
        assertTrue(Files.isDirectory(escaped.resolve("_2=bar+%2523")));

        Path hiveSpecial = DeltaVerificationTables.extractTable(
                "hive/deltatbl-special-chars-in-partition-column", tempDir);
        assertTrue(Files.isDirectory(hiveSpecial.resolve("c2=+ %3D%251")));

        Path crcTable = DeltaVerificationTables.extractTable("125-iterator-bug", tempDir);
        assertTrue(Files.isRegularFile(
                crcTable.resolve("_delta_log/.00000000000000000010.checkpoint.parquet.crc")));

        Path directCopy = tempDir.resolve("custom-dest");
        DeltaVerificationTables.copyTableContents("snapshot-data0", directCopy);
        assertTrue(Files.isRegularFile(directCopy.resolve("_delta_log/00000000000000000000.json")));

        try (InputStream in = DeltaVerificationTables.openFileStream(
                "snapshot-data0", "_delta_log/00000000000000000000.json")) {
            String commitJson = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(commitJson.contains("\"protocol\""));
        }

        assertThrows(
                IllegalArgumentException.class,
                () -> DeltaVerificationTables.extractTable("non-existent-table", tempDir));
    }

    @Test
    void extractsPartitionedRemoveWithoutPartitionValuesFixture(@TempDir Path tempDir) throws IOException {
        Path tableDir = DeltaVerificationTables.extractTable(
                "partitioned-remove-without-partition-values", tempDir);
        assertTrue(Files.isDirectory(tableDir.resolve("_delta_log")));
        assertTrue(Files.isDirectory(tableDir.resolve("part=a")));
        assertTrue(Files.isDirectory(tableDir.resolve("part=b")));
        assertTrue(Files.isDirectory(tableDir.resolve("part=c")));

        String commit0 = new String(
                Files.readAllBytes(tableDir.resolve("_delta_log/00000000000000000000.json")),
                StandardCharsets.UTF_8);
        assertTrue(commit0.contains("\"partitionColumns\":[\"part\"]"));

        String commit1 = new String(
                Files.readAllBytes(tableDir.resolve("_delta_log/00000000000000000001.json")),
                StandardCharsets.UTF_8);
        assertTrue(commit1.contains("\"remove\":{"));
        assertFalse(commit1.contains("\"partitionValues\""));
        assertFalse(commit1.contains("\"extendedFileMetadata\""));
    }
}
