package com.example.darkmatter.support;

import com.example.darkmatter.model.SysInfo;

import java.lang.management.ManagementFactory;

public final class SysInfoFactory {

    private SysInfoFactory() {}

    public static SysInfo create() {
        var osBean = ManagementFactory.getOperatingSystemMXBean();
        long total = 0;
        long free = 0;
        if (osBean instanceof com.sun.management.OperatingSystemMXBean sun) {
            total = sun.getTotalPhysicalMemorySize();
            free = sun.getFreePhysicalMemorySize();
        }
        double totalGb = total > 0 ? round2(total / (1024.0 * 1024 * 1024)) : 0;
        double freeGb = free > 0 ? round2(free / (1024.0 * 1024 * 1024)) : 0;
        String proc = "N/A";
        if (osBean instanceof com.sun.management.OperatingSystemMXBean sun) {
            try {
                proc = sun.getName();
            } catch (Exception ignored) {
                /* keep N/A */
            }
        }
        String javaVer = System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")";
        return new SysInfo(
                javaVer,
                System.getProperty("os.name"),
                System.getProperty("os.version"),
                System.getProperty("os.arch"),
                proc,
                totalGb,
                freeGb,
                osBean.getAvailableProcessors());
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
