package com.groupbuy.group;

import com.groupbuy.group.GroupDtos.*;
import com.groupbuy.user.CurrentUserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** CUSTOMER-only group actions. */
@RestController
@RequestMapping("/api/customer/groups")
public class CustomerGroupController {

    private final GroupService groups;
    private final CurrentUserService currentUser;

    public CustomerGroupController(GroupService groups, CurrentUserService currentUser) {
        this.groups = groups;
        this.currentUser = currentUser;
    }

    /** 201 if a new group was created, 200 if the caller joined an existing matching group. */
    @PostMapping
    public ResponseEntity<GroupDto> createOrJoin(@Valid @RequestBody CreateGroupRequest req, Authentication auth) {
        CreateResult result = groups.createOrJoin(currentUser.require(auth), req);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.group());
    }

    @GetMapping
    public List<GroupDto> mine(Authentication auth) {
        return groups.myGroups(currentUser.require(auth));
    }

    @PostMapping("/{id}/join")
    public GroupDto join(@PathVariable Long id, Authentication auth) {
        return groups.join(currentUser.require(auth), id);
    }

    @PostMapping("/{id}/leave")
    public GroupDto leave(@PathVariable Long id, Authentication auth) {
        return groups.leave(currentUser.require(auth), id);
    }
}
