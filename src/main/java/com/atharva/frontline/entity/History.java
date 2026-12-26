package com.atharva.frontline.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "history")
public class History extends Audit{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "role")
    private String role;

    @Column(name ="message")
    private String message;

    @Column(name = "client_message_id")
    private UUID clientMessageId;

    @ManyToOne
    @JoinColumn(name = "chat_id")
    private Chat chat;

    @ManyToOne
    @JoinColumn(name = "agent_id")
    private Users agent;

    @ManyToOne
    @JoinColumn(name = "customer_id")
    private Customer customer;

}
