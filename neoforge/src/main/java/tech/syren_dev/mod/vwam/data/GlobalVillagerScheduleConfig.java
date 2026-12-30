package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonObject;

public class GlobalVillagerScheduleConfig {
    private final int sleepStart;
    private final int sleepEnd;
    private final int workStart;
    private final int workEnd;
    private final int socialStart;
    private final int socialEnd;

    public GlobalVillagerScheduleConfig(int sleepStart, int sleepEnd, int workStart, int workEnd, int socialStart, int socialEnd) {
        this.sleepStart = sleepStart;
        this.sleepEnd = sleepEnd;
        this.workStart = workStart;
        this.workEnd = workEnd;
        this.socialStart = socialStart;
        this.socialEnd = socialEnd;
    }

    public static GlobalVillagerScheduleConfig defaults() {
        return new GlobalVillagerScheduleConfig(14000, 24000, 2000, 8000, 8000, 11000);
    }

    public static GlobalVillagerScheduleConfig fromJson(JsonObject json) {
        if (json == null) {
            return defaults();
        }
        int sleepStart = readRange(json, DataKeys.GlobalScheduleFile.SLEEP_START, 14000);
        int sleepEnd = readRange(json, DataKeys.GlobalScheduleFile.SLEEP_END, 24000);
        int workStart = readRange(json, DataKeys.GlobalScheduleFile.WORK_START, 2000);
        int workEnd = readRange(json, DataKeys.GlobalScheduleFile.WORK_END, 8000);
        int socialStart = readRange(json, DataKeys.GlobalScheduleFile.SOCIAL_START, 8000);
        int socialEnd = readRange(json, DataKeys.GlobalScheduleFile.SOCIAL_END, 11000);

        return new GlobalVillagerScheduleConfig(sleepStart, sleepEnd, workStart, workEnd, socialStart, socialEnd);
    }

    private static int readRange(JsonObject json, String key, int fallback) {
        if (!json.has(key)) {
            return fallback;
        }
        int v = json.get(key).getAsInt();
        if (v < 0)
            v = 0;
        if (v > 24000)
            v = 24000;
        return v;
    }

    private static boolean inWindow(long dayTime, int start, int end) {
        if (start <= end) {
            return dayTime >= start && dayTime < end;
        }
        return dayTime >= start || dayTime < end;
    }

    public boolean isWorkTime(long dayTime) {
        return inWindow(dayTime, workStart, workEnd);
    }

    public boolean isSleepTime(long dayTime) {
        return inWindow(dayTime, sleepStart, sleepEnd);
    }

    public boolean isSocialTime(long dayTime) {
        return inWindow(dayTime, socialStart, socialEnd);
    }

    public int getWorkStart() {
        return workStart;
    }

    public int getWorkEnd() {
        return workEnd;
    }
}
