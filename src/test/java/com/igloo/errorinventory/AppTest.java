package com.igloo.errorinventory;

import com.igloo.errorinventory.cli.InventoryCommand;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppTest {

    @Test
    void testApp() {
        assertTrue(true);
    }

    @Test
    void helpOptionDoesNotRequireScanArguments() {
        int exitCode = new CommandLine(new InventoryCommand()).execute("--help");

        assertEquals(0, exitCode);
    }
}