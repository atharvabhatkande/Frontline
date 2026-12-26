package com.atharva.frontline.config;

import com.atharva.frontline.entity.Users;
import com.atharva.frontline.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;

import static com.atharva.frontline.constants.AuthConstants.SYSTEM_PROMPT;

@Service
@RequiredArgsConstructor
public class CopilotService {
    private final ChatClient chatClient;
    private final TicketService ticketService;
    private final Environment environment;

    @Value("${frontline.local.ai-mode:live}")
    private String mode;

    public CopilotResponse chat(CopilotRequest request, Users actor) {
        var ticket = ticketService.requireTicketParticipant(request.ticketNo(), actor);
        if ("mock".equals(mode) && environment.acceptsProfiles(Profiles.of("local"))) {
            String draft = "Thanks for reaching out about ticket " + ticket.getTicketNo()
                    + ". Please confirm what you are seeing now and whether the issue is still reproducible. "
                    + "We will review your update and share the next steps.";
            return new CopilotResponse(draft, "local");
        }
        TicketTools tools = new TicketTools(ticketService, request.ticketNo(), actor);
        String response = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(request.message())
                .tools(tools)
                .call()
                .content();
        return new CopilotResponse(response, "live");
    }
}
