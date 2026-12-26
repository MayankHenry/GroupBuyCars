package com.groupbuy.group;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GroupScheduler {

    private final GroupService groupService;
    private final GroupLifecycleService lifecycle;

    public GroupScheduler(GroupService groupService, GroupLifecycleService lifecycle) {
        this.groupService = groupService;
        this.lifecycle = lifecycle;
    }

    @Scheduled(fixedDelayString = "${app.groups.scheduler-interval-ms}", initialDelay = 15000)
    public void run() {
        groupService.closeExpiredQuoteWindows();   // OPEN_FOR_QUOTES -> CLOSED at the deadline
        lifecycle.advanceClosedGroups();           // CLOSED -> SELECTION or EXPIRED
        groupService.expireStaleCollectingGroups();
    }
}
