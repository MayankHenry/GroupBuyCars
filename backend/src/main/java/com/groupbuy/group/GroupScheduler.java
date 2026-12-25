package com.groupbuy.group;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GroupScheduler {

    private final GroupService groupService;

    public GroupScheduler(GroupService groupService) {
        this.groupService = groupService;
    }

    @Scheduled(fixedDelayString = "${app.groups.scheduler-interval-ms}", initialDelay = 15000)
    public void run() {
        groupService.closeExpiredQuoteWindows();
        groupService.expireStaleCollectingGroups();
    }
}
