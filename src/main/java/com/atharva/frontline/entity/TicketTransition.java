package com.atharva.frontline.entity;

import com.atharva.frontline.enums.TicketStatus;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "ticket_transition")
public class TicketTransition extends Audit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status")
    private TicketStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false)
    private TicketStatus status;

    @Column(name = "resolution_comment")
    private String resolutionComment;

    @ManyToOne
    @JoinColumn(name = "actor_user_id")
    private Users staff;

    @ManyToOne
    @JoinColumn(name = "actor_customer_id")
    private Customer customer;
}
