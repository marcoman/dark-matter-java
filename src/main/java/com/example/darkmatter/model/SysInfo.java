package com.example.darkmatter.model;

public record SysInfo(
        String javaVersion,
        String os,
        String osRelease,
        String machine,
        String processor,
        double memoryTotalGb,
        double memoryAvailableGb,
        int cpuCount) {}
