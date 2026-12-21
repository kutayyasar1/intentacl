package com.intentacl.api;

import com.intentacl.adapter.ControllerRule;
import com.intentacl.auth.AppUser;
import com.intentacl.auth.Role;
import com.intentacl.conflict.Conflict;
import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObject;
import com.intentacl.rule.AclRule;
import com.intentacl.translation.TranslationAttempt;
import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.Decision;
import com.intentacl.workflow.ImpactSummary;
import com.intentacl.workflow.NetworkSnapshot;
import com.intentacl.workflow.StatusEvent;
import com.intentacl.workflow.PlannedChange;
import com.intentacl.workflow.TranslationSummary;
import java.time.Instant;
import java.util.List;

/**
 * REST yanıtlarının biçimleri. İç nesneler doğrudan dışarı verilmez; alan adları burada sabitlenir,
 * böylece iç modeldeki bir değişiklik arayüzü sessizce bozmaz.
 */
public final class ApiViews {

    private ApiViews() {
    }

    /** Bir adres ya da port: envanterdeki adı ve gerçek değeri. */
    public record Named(String name, String value) {
    }

    public record RuleView(String id, String operation, int priority, String action, Named source,
                           Named destination, String protocol, Named port, String rationale,
                           List<String> controllerRuleIds) {

        static RuleView of(PlannedChange c) {
            AclRule r = c.rule();
            return new RuleView(r.id(), c.operation().irValue(), r.priority(), r.action().irValue(),
                    new Named(c.sourceName(), r.source().toString()),
                    new Named(c.destinationName(), r.destination().toString()), r.protocol().irValue(),
                    new Named(c.portName(), r.destinationPort().toString()), c.rationale(), c.controllerRuleIds());
        }
    }

    public record ConflictView(String type, String severity, String ruleId, String otherId, String intersection,
                               String description) {

        static ConflictView of(Conflict c) {
            return new ConflictView(c.type().name(), c.severity().name(), c.candidateRuleId(), c.otherId(),
                    c.intersection(), c.description());
        }
    }

    public record AttemptView(int number, String provider, String model, String promptVersion, String status,
                              long durationMillis, int promptTokens, int completionTokens, double estimatedCost,
                              List<String> errors, String rawOutput, Instant at) {

        static AttemptView of(TranslationAttempt a) {
            return new AttemptView(a.number(), a.provider(), a.model(), a.promptVersion(), a.status().name(),
                    a.durationMillis(), a.promptTokens(), a.completionTokens(), a.estimatedCost(), a.errors(),
                    a.rawOutput(), a.at());
        }
    }

    public record TranslationView(String outcome, String question, String failure, long totalDurationMillis,
                                  int totalTokens, double totalCost, List<AttemptView> attempts) {

        static TranslationView of(TranslationSummary t) {
            return new TranslationView(t.outcome().name(), t.question(), t.failure(), t.totalDurationMillis(),
                    t.totalTokens(), t.totalCost(), t.attempts().stream().map(AttemptView::of).toList());
        }
    }

    public record DecisionView(boolean approved, String actor, String note, Instant at) {

        static DecisionView of(Decision d) {
            return d == null ? null : new DecisionView(d.approved(), d.actor(), d.note(), d.at());
        }
    }

    /** Durum geçmişinin bir satırı. */
    public record StatusEventView(String status, String detail, String actor, Instant at) {

        static StatusEventView of(StatusEvent e) {
            return new StatusEventView(e.status().name(), e.detail(), e.actor(), e.at());
        }
    }

    public record ChangeSetView(long id, String intent, String submittedBy, Instant createdAt, Instant updatedAt,
                                String status, String detail, boolean canApprove, boolean canReject,
                                List<RuleView> changes, List<ConflictView> conflicts, boolean hasBlockingConflict,
                                TranslationView translation, DecisionView decision, List<String> applyLog,
                                boolean canRevise, Long revisionOf, Long revisedAs, ImpactSummary impact,
                                Long revertOf) {

        static ChangeSetView of(ChangeSet cs) {
            return new ChangeSetView(cs.id(), cs.intent(), cs.submittedBy(), cs.createdAt(), cs.updatedAt(),
                    cs.status().name(), cs.detail(), cs.status().canBeApproved(), cs.status().canBeRejected(),
                    cs.changes().stream().map(RuleView::of).toList(),
                    cs.conflicts().conflicts().stream().map(ConflictView::of).toList(),
                    cs.conflicts().hasBlocking(), TranslationView.of(cs.translation()),
                    DecisionView.of(cs.decision()), cs.applyLog(),
                    cs.status().canBeRevised() && cs.revertOf() == null && !cs.isRemoval(), cs.revisionOf(),
                    cs.revisedAs(), ImpactSummary.of(cs.intent(), cs.changes()), cs.revertOf());
        }
    }

    /**
     * Ağdaki bir kural.
     *
     * @param origin kuralı koyan değişiklik kümesi; kural IntentACL dışından konduysa {@code null}
     */
    public record NetworkRuleView(String controllerId, String switchId, int priority, String action, Named source,
                                  Named destination, String protocol, Named port, RuleOriginView origin) {

        static NetworkRuleView of(ControllerRule cr, Inventory inventory, ChangeSet origin) {
            AclRule r = cr.rule();
            return new NetworkRuleView(cr.controllerId(), cr.switchId(), r.priority(), r.action().irValue(),
                    new Named(NetworkSnapshot.nameOf(r.source(), inventory), r.source().toString()),
                    new Named(NetworkSnapshot.nameOf(r.destination(), inventory), r.destination().toString()),
                    r.protocol().irValue(),
                    new Named(NetworkSnapshot.portNameOf(r.protocol(), r.destinationPort(), inventory),
                            r.destinationPort().toString()),
                    origin == null ? null : RuleOriginView.of(origin));
        }
    }

    /** Kuralı ağa koyan değişiklik kümesi: niyet, giren, onaylayan ve uygulanma zamanı. */
    public record RuleOriginView(long changeSetId, String intent, String submittedBy, String approvedBy,
                                 Instant appliedAt) {

        static RuleOriginView of(ChangeSet cs) {
            return new RuleOriginView(cs.id(), cs.intent(), cs.submittedBy(),
                    cs.decision() == null ? null : cs.decision().actor(), cs.updatedAt());
        }
    }

    public record InventoryObjectView(String name, String type, String value, String description) {

        static InventoryObjectView of(InventoryObject o) {
            return new InventoryObjectView(o.name(), o.type().value(), o.value(), o.description());
        }
    }

    public record ProtectedFlowView(String id, String name, String source, String destination, String protocol,
                                    String port) {

        static ProtectedFlowView of(ProtectedFlow f) {
            return new ProtectedFlowView(f.id(), f.name(), f.source().toString(), f.destination().toString(),
                    f.protocol().irValue(), f.destinationPort().toString());
        }
    }

    /** Bir kullanıcı; parola özeti hiçbir yanıtta yer almaz. */
    public record UserView(String username, List<String> roles, List<String> roleLabels, boolean enabled,
                           Instant createdAt, Instant updatedAt) {

        static UserView of(AppUser u) {
            List<Role> sorted = u.roles().stream().sorted().toList();
            return new UserView(u.username(), sorted.stream().map(Role::name).toList(),
                    sorted.stream().map(Role::label).toList(), u.enabled(), u.createdAt(), u.updatedAt());
        }
    }

    /** {@code GET /api/auth/session}: oturumdaki kullanıcı (yoksa {@code null}) ve iş akışı kuralları. */
    public record SessionView(UserView user, boolean separationOfDuties) {
    }
}
