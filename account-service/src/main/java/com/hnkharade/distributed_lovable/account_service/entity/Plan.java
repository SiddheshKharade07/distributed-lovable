package com.hnkharade.distributed_lovable.account_service.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@AllArgsConstructor
@NoArgsConstructor
public class Plan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Column(unique = true)
    private String stripePriceId;

    private Integer maxProjects;

    private Integer maxTokensPerDay;

    private Integer maxPreviews; //max numbers of previews allowed per plan

    @Column(nullable = false)
    private Boolean unlimitedAi; //unlimited access to LLM, ignore maxTokensPerDay if true

    @Column(nullable = false)
    private Boolean active;
}
