package com.atharva.frontline.config;

import com.atharva.frontline.entity.Users;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/copilot")
@RequiredArgsConstructor
public class CopilotController {
    private final CopilotService copilotService;

    @PostMapping("/chat")
    public CopilotResponse chat(@Valid @RequestBody CopilotRequest request, @AuthenticationPrincipal Users actor) {
        return copilotService.chat(request, actor);
    }
}
