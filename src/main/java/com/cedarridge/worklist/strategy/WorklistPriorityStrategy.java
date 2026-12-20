package com.cedarridge.worklist.strategy;

import com.cedarridge.member.entity.Member;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
public class WorklistPriorityStrategy {
    private final int veryHighRiskWeight;
    private final int highRiskWeight;
    private final int moderateRiskWeight;
    private final int lowRiskWeight;
    private final int perOpenGapWeight;
    private final int noPreviousContactWeight;
    private final int staleContactWeight;
    private final int staleContactDays;

    public WorklistPriorityStrategy(
        @Value("${cedarridge.worklist.priority.risk.very-high:400}") int veryHighRiskWeight,
        @Value("${cedarridge.worklist.priority.risk.high:300}") int highRiskWeight,
        @Value("${cedarridge.worklist.priority.risk.moderate:200}") int moderateRiskWeight,
        @Value("${cedarridge.worklist.priority.risk.low:100}") int lowRiskWeight,
        @Value("${cedarridge.worklist.priority.open-gap:25}") int perOpenGapWeight,
        @Value("${cedarridge.worklist.priority.no-contact:10}") int noPreviousContactWeight,
        @Value("${cedarridge.worklist.priority.stale-contact:5}") int staleContactWeight,
        @Value("${cedarridge.worklist.priority.stale-days:30}") int staleContactDays) {
        if (veryHighRiskWeight < 0 || highRiskWeight < 0 || moderateRiskWeight < 0
            || lowRiskWeight < 0 || perOpenGapWeight < 0 || noPreviousContactWeight < 0
            || staleContactWeight < 0 || staleContactDays < 1) {
            throw new IllegalArgumentException("Worklist priority values must be non-negative and stale-days positive");
        }
        this.veryHighRiskWeight = veryHighRiskWeight;
        this.highRiskWeight = highRiskWeight;
        this.moderateRiskWeight = moderateRiskWeight;
        this.lowRiskWeight = lowRiskWeight;
        this.perOpenGapWeight = perOpenGapWeight;
        this.noPreviousContactWeight = noPreviousContactWeight;
        this.staleContactWeight = staleContactWeight;
        this.staleContactDays = staleContactDays;
    }

    public Priority calculate(Member member, List<String> openGaps, OffsetDateTime now) {
        int risk = riskWeight(member.getRiskLevel());
        boolean noPreviousContact = member.getLastContactAt() == null;
        boolean staleContact = !noPreviousContact
            && member.getLastContactAt().isBefore(now.minusDays(staleContactDays));
        int score = risk + perOpenGapWeight * openGaps.size()
            + (noPreviousContact ? noPreviousContactWeight : 0)
            + (staleContact ? staleContactWeight : 0);
        String explanation = "risk=" + risk + ", open_gaps=" + openGaps.size() + "x" + perOpenGapWeight
            + (noPreviousContact ? ", no_previous_contact=" + noPreviousContactWeight : "")
            + (staleContact ? ", stale_contact=" + staleContactWeight : "");
        return new Priority(score, explanation);
    }

    public int riskWeight(String riskLevel) {
        if (riskLevel == null) return 0;
        return switch (riskLevel) {
            case "Very High" -> veryHighRiskWeight;
            case "High" -> highRiskWeight;
            case "Moderate" -> moderateRiskWeight;
            case "Low" -> lowRiskWeight;
            default -> 0;
        };
    }

    public int perOpenGapWeight() { return perOpenGapWeight; }
    public int noPreviousContactWeight() { return noPreviousContactWeight; }
    public int staleContactWeight() { return staleContactWeight; }
    public int staleContactDays() { return staleContactDays; }
    public int veryHighRiskWeight() { return veryHighRiskWeight; }
    public int highRiskWeight() { return highRiskWeight; }
    public int moderateRiskWeight() { return moderateRiskWeight; }
    public int lowRiskWeight() { return lowRiskWeight; }

    public record Priority(int score, String explanation) {}
}
