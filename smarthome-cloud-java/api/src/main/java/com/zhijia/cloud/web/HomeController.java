package com.zhijia.cloud.web;

import com.zhijia.cloud.entity.HomeEntity;
import com.zhijia.cloud.entity.HomeMemberEntity;
import com.zhijia.cloud.repository.DeviceRepository;
import com.zhijia.cloud.repository.HomeMemberRepository;
import com.zhijia.cloud.repository.HomeRepository;
import com.zhijia.cloud.service.HomeAccessService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** 家庭 CRUD；删除需 step-up。 */
@RestController
public class HomeController {
    private final HomeRepository homeRepository;
    private final HomeMemberRepository homeMemberRepository;
    private final DeviceRepository deviceRepository;
    private final AuthSupport authSupport;
    private final HomeAccessService homeAccess;

    public HomeController(
            HomeRepository homeRepository,
            HomeMemberRepository homeMemberRepository,
            DeviceRepository deviceRepository,
            AuthSupport authSupport,
            HomeAccessService homeAccess) {
        this.homeRepository = homeRepository;
        this.homeMemberRepository = homeMemberRepository;
        this.deviceRepository = deviceRepository;
        this.authSupport = authSupport;
        this.homeAccess = homeAccess;
    }

    public record CreateHomeIn(String name) {}

    @GetMapping("/v1/homes")
    @Transactional(readOnly = true)
    public Map<String, Object> listHomes(HttpServletRequest request) {
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        List<HomeMemberEntity> memberships = homeMemberRepository.findByUserId(ctx.user().getId());
        List<Map<String, Object>> homes = new ArrayList<>();
        for (HomeMemberEntity m : memberships) {
            HomeEntity home = homeRepository.findById(m.getHomeId()).orElse(null);
            if (home == null) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", home.getId());
            item.put("name", home.getName());
            item.put("role", m.getRole());
            item.put("created_at", home.getCreatedAt().toString());
            homes.add(item);
        }
        return Map.of("homes", homes);
    }

    @PostMapping("/v1/homes")
    @Transactional
    public ResponseEntity<Map<String, Object>> createHome(
            @RequestBody CreateHomeIn body, HttpServletRequest request) {
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        String name = body.name() != null && !body.name().isBlank() ? body.name().trim() : "我的家";
        HomeEntity home = new HomeEntity();
        home.setName(name);
        home.setOwnerId(ctx.user().getId());
        homeRepository.save(home);
        HomeMemberEntity member = new HomeMemberEntity();
        member.setHomeId(home.getId());
        member.setUserId(ctx.user().getId());
        member.setRole("owner");
        homeMemberRepository.save(member);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", home.getId());
        out.put("name", home.getName());
        out.put("role", "owner");
        out.put("created_at", home.getCreatedAt().toString());
        return ResponseEntity.status(HttpStatus.CREATED).body(out);
    }

    // 查看某个家庭：home_id 放在查询参数 ?home_id= 后面
    @GetMapping("/v1/homes/detail")
    @Transactional(readOnly = true)
    public Map<String, Object> getHome(
            @RequestParam(value = "home_id", required = false) String homeIdRaw,
            HttpServletRequest request) {
        // 先检查编号是否合规，再查家庭
        String homeId = ResourceIds.require(homeIdRaw, "home_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        HomeEntity home = homeAccess.ensureMember(ctx.user().getId(), homeId);
        if (home == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        int memberCount = homeMemberRepository.findByHomeId(homeId).size();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", home.getId());
        out.put("name", home.getName());
        out.put("role", "owner");
        out.put("created_at", home.getCreatedAt().toString());
        out.put("member_count", memberCount);
        return out;
    }

    // 删除家庭：home_id 放在查询参数里，不要放到 Body
    @DeleteMapping("/v1/homes")
    @Transactional
    public Map<String, Object> deleteHome(
            @RequestParam(value = "home_id", required = false) String homeIdRaw,
            HttpServletRequest request) {
        // 先检查编号是否合规，再查家庭
        String homeId = ResourceIds.require(homeIdRaw, "home_id");
        var user = authSupport.requireStepUp(request, "step_up_delete_home");
        HomeEntity home = homeAccess.ensureMember(user.getId(), homeId);
        if (home == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        deviceRepository.deleteByHomeId(homeId);
        homeMemberRepository.deleteByHomeId(homeId);
        homeRepository.delete(home);
        return Map.of("ok", true);
    }
}