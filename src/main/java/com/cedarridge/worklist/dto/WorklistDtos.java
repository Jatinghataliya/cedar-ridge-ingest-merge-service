package com.cedarridge.worklist.dto;

import java.util.List;

public class WorklistDtos {
    public record WorklistItem(String mbrId, String careManager, String riskLevel, List<String> openGaps,
                               int priorityScore, String priorityExplanation, String enrollmentStatus,
                               List<String> eligibleChannels) {}
    private WorklistDtos() {}
}
