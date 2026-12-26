package com.atharva.frontline.config;

import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.TicketStatus;
import com.atharva.frontline.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;

import java.util.List;

@RequiredArgsConstructor
public class TicketTools {
    private final TicketService ticketService;
    private final String ticketNo;
    private final Users actor;

    @Tool(description = "Returns ticket numbers and statuses from the selected customer's authorized history")
    public List<TicketHistoryItem> getCustomerHistory() {
        return ticketService.getCustomerHistory(ticketNo, actor).stream()
                .map(ticket -> new TicketHistoryItem(ticket.getTicketNumber(), ticket.getTicketStatus()))
                .toList();
    }

    public record TicketHistoryItem(String ticketNumber, TicketStatus status) {}
}
