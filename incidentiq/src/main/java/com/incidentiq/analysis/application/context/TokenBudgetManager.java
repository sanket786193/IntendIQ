package com.incidentiq.analysis.application.context;

import com.incidentiq.analysis.domain.model.EvidenceReference;
import com.incidentiq.analysis.domain.model.InvestigationContext.CompressedLogGroup;
import com.incidentiq.analysis.domain.model.InvestigationContext.HumanNote;
import com.incidentiq.analysis.domain.model.InvestigationContext.TimelineFact;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Approximate deterministic token budgeting preserving critical evidence identifiers
 * and reserving capacity for system instructions, tool definitions, and structured output.
 */
@Component
public class TokenBudgetManager {

    private static final int CHARS_PER_TOKEN_APPROX = 4;
    private static final int SYSTEM_AND_SCHEMA_OVERHEAD_TOKENS = 650;
    private static final int TOOL_DEFINITION_OVERHEAD_TOKENS = 400;

    public BudgetedSections applyBudget(
            List<EvidenceReference> evidenceRegistry,
            List<CompressedLogGroup> logGroups,
            List<TimelineFact> timelineFacts,
            List<HumanNote> humanNotes,
            int maxInputTokens,
            int maxOutputTokens,
            boolean toolsEnabled
    ) {
        int overhead = SYSTEM_AND_SCHEMA_OVERHEAD_TOKENS
                + (toolsEnabled ? TOOL_DEFINITION_OVERHEAD_TOKENS : 0);
        // Reserve space for structured output inside overall context window when small budgets are configured
        int effectiveInputBudget = Math.max(400, maxInputTokens - Math.min(maxOutputTokens / 4, maxInputTokens / 5) - overhead);

        List<EvidenceReference> keptEvidence = new ArrayList<>(evidenceRegistry);
        List<CompressedLogGroup> keptGroups = new ArrayList<>(logGroups);
        List<TimelineFact> keptTimeline = new ArrayList<>(timelineFacts);
        List<HumanNote> keptNotes = new ArrayList<>(humanNotes);

        boolean truncated = false;
        int droppedItems = 0;

        while (estimateTokens(keptEvidence, keptGroups, keptTimeline, keptNotes) > effectiveInputBudget) {
            if (keptTimeline.size() > 5) {
                keptTimeline.removeLast();
                truncated = true;
                droppedItems++;
            } else if (keptNotes.size() > 3) {
                keptNotes.removeLast();
                truncated = true;
                droppedItems++;
            } else if (keptGroups.size() > 3) {
                keptGroups.removeLast();
                truncated = true;
                droppedItems++;
            } else if (keptEvidence.size() > 5) {
                keptEvidence.removeLast();
                truncated = true;
                droppedItems++;
            } else {
                break;
            }
        }

        int finalEstimate = estimateTokens(keptEvidence, keptGroups, keptTimeline, keptNotes) + overhead;
        return new BudgetedSections(
                List.copyOf(keptEvidence),
                List.copyOf(keptGroups),
                List.copyOf(keptTimeline),
                List.copyOf(keptNotes),
                truncated,
                droppedItems,
                finalEstimate
        );
    }

    public static int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return Math.max(1, (text.length() + CHARS_PER_TOKEN_APPROX - 1) / CHARS_PER_TOKEN_APPROX);
    }

    private int estimateTokens(
            List<EvidenceReference> evidence,
            List<CompressedLogGroup> groups,
            List<TimelineFact> timeline,
            List<HumanNote> notes
    ) {
        int chars = 200; // incident + detection header metadata
        for (EvidenceReference e : evidence) {
            chars += len(e.evidenceIdentifier()) + len(e.evidenceType()) + len(e.sanitizedSummary()) + 32;
        }
        for (CompressedLogGroup g : groups) {
            chars += len(g.level()) + len(g.exceptionType()) + len(g.normalizedMessage()) + len(g.topStackFrame()) + 48;
        }
        for (TimelineFact t : timeline) {
            chars += len(t.eventType()) + len(t.summary()) + 32;
        }
        for (HumanNote n : notes) {
            chars += len(n.commentType()) + len(n.sanitizedContent()) + 32;
        }
        return Math.max(1, chars / CHARS_PER_TOKEN_APPROX);
    }

    private int len(String s) {
        return s == null ? 0 : s.length();
    }

    public record BudgetedSections(
            List<EvidenceReference> evidenceRegistry,
            List<CompressedLogGroup> logGroups,
            List<TimelineFact> timelineFacts,
            List<HumanNote> humanNotes,
            boolean truncated,
            int droppedItems,
            int estimatedInputTokens
    ) {
    }
}
