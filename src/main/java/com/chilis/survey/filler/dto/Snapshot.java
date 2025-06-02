package com.chilis.survey.filler.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Snapshot {
    private Long snapshotId;
    @Builder.Default
    private Integer rating = 5;
    @Builder.Default
    private String comment = "";
    private Set<Reason> reasons;
}
