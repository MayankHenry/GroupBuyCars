package com.groupbuy.group;

import com.groupbuy.group.GroupDtos.GroupDto;
import com.groupbuy.user.CurrentUserService;
import com.groupbuy.user.User;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Public, read-only group browsing. If a valid token is sent, `joined` reflects the caller. */
@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private final GroupService groups;
    private final CurrentUserService currentUser;

    public GroupController(GroupService groups, CurrentUserService currentUser) {
        this.groups = groups;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<GroupDto> list(@RequestParam(required = false) Long variantId,
                               @RequestParam(required = false) Long modelId,
                               @RequestParam(required = false) String city,
                               @RequestParam(required = false) GroupStatus status,
                               Authentication auth) {
        User viewer = currentUser.optional(auth).orElse(null);
        return groups.list(variantId, modelId, city, status, viewer);
    }

    @GetMapping("/{id}")
    public GroupDto get(@PathVariable Long id, Authentication auth) {
        return groups.get(id, currentUser.optional(auth).orElse(null));
    }
}
