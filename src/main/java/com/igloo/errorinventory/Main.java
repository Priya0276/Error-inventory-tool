package com.igloo.errorinventory;

import com.igloo.errorinventory.cli.InventoryCommand;
import picocli.CommandLine;

public class Main {

    public static void main(String[] args) {

        int exitCode = new CommandLine(new InventoryCommand())
                .execute(args);

        System.exit(exitCode);
    }
}