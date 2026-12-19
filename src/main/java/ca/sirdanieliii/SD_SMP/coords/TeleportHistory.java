package ca.sirdanieliii.SD_SMP.coords;

import org.jetbrains.annotations.Nullable;

import java.util.*;

/** Each history link identifies a visit, even after the cursor moves or a branch is discarded. */
public final class TeleportHistory {
    private static final int MAX_VISITS = 100;
    private static final int MAX_CLICKS = 256;
    private final List<Visit> visits = new ArrayList<>();
    private final Map<UUID, CoordLocation> clicks = new LinkedHashMap<>();
    private int cursor = -1;

    public record Visit(UUID id, CoordLocation location) {}

    public UUID createClick(CoordLocation target) {
        if (clicks.size() >= MAX_CLICKS) clicks.remove(clicks.keySet().iterator().next());
        UUID token = UUID.randomUUID();
        clicks.put(token, target);
        return token;
    }

    @Nullable
    public CoordLocation getClick(UUID token) {
        return clicks.get(token);
    }

    public List<Visit> getVisits() {
        return Collections.unmodifiableList(visits);
    }

    @Nullable
    public Visit relative(int offset) {
        int index = cursor + offset;
        return index < 0 || index >= visits.size() ? null : visits.get(index);
    }

    @Nullable
    public Visit find(UUID id) {
        for (Visit visit : visits) {
            if (visit.id().equals(id)) return visit;
        }
        return null;
    }

    // Call only after a successful teleport, so a cancelled trip leaves both directions available.
    public void select(Visit visit) {
        int index = visits.indexOf(visit);
        if (index >= 0) cursor = index;
    }

    public void record(CoordLocation from, CoordLocation to) {
        visits.subList(cursor + 1, visits.size()).clear();
        // Walking between clicks makes the departure point a separate place to return to.
        if (cursor < 0 || !visits.get(cursor).location().samePosition(from)) {
            visits.add(new Visit(UUID.randomUUID(), from));
        }
        visits.add(new Visit(UUID.randomUUID(), to));
        if (visits.size() > MAX_VISITS) visits.subList(0, visits.size() - MAX_VISITS).clear();
        cursor = visits.size() - 1;
    }
}
