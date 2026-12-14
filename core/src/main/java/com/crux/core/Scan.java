package com.crux.core;

final class Scan {
    interface Progress {
        void on(String step);
    }

    static String run(Elm elm, Progress progress) {
        if (elm == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("Adapter: ").append(elm.version).append(" · ").append(elm.protocol).append('\n');
        if (progress != null) progress.on("VIN & DTCs");
        try {
            String vin = elm.vin();
            if (vin != null && !vin.isEmpty()) sb.append("VIN: ").append(vin).append('\n');
        } catch (Throwable ignored) { }
        try {
            sb.append("Stored DTCs: ").append(elm.dtcs(false)).append('\n');
            sb.append("Pending DTCs: ").append(elm.dtcs(true)).append('\n');
        } catch (Throwable ignored) { }
        if (progress != null) progress.on("Live PIDs");
        for (Obd.Sensor s : Obd.ALL) {
            if (s.has()) {
                sb.append(s.label).append(": ").append(s.text()).append(' ').append(s.unit).append('\n');
            }
        }
        return sb.toString();
    }
}
