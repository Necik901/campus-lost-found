package com.campus.lostfound.controller;

import com.campus.lostfound.common.ApiResponse;
import com.campus.lostfound.dto.MatchDtos;
import com.campus.lostfound.service.MatchService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 匹配记录接口。
 */
@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;

    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    /** 全站高分匹配榜。 */
    @GetMapping("/hot")
    public ApiResponse<List<MatchDtos.MatchVO>> hot() {
        return ApiResponse.ok(matchService.hotMatches());
    }

    /** 用户确认「这是我丢的东西」。 */
    @PostMapping("/{id}/confirm")
    public ApiResponse<Void> confirm(@PathVariable Long id) {
        matchService.confirm(id);
        return ApiResponse.ok();
    }

    /** 标记为不相关，避免反复打扰。 */
    @PostMapping("/{id}/ignore")
    public ApiResponse<Void> ignore(@PathVariable Long id) {
        matchService.ignore(id);
        return ApiResponse.ok();
    }
}
