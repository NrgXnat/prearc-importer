package org.nrg.xnat;

import org.nrg.dcm.Attributes;
import org.nrg.dcm.xnat.AbstractConditionalAttrDef;

import java.util.Collection;

public abstract class LabelAttrRuleBuilder {
    public abstract Collection<? extends AbstractConditionalAttrDef.Rule> getInjectedRules();

    public enum LabelType {
        SUBJECT("subject_ID", SubjectLabelAttrRuleBuilder.class, new AbstractConditionalAttrDef.Rule[] {
                new AbstractConditionalAttrDef.ContainsAssignmentRule(Attributes.PatientComments, "Subject"),
                new AbstractConditionalAttrDef.ContainsAssignmentRule(Attributes.StudyComments, "Subject"),
                new AbstractConditionalAttrDef.EqualsRule(Attributes.PatientName)
        }),
        SESSION("label", SessionLabelAttrRuleBuilder.class, new AbstractConditionalAttrDef.Rule[] {
                new AbstractConditionalAttrDef.ContainsAssignmentRule(Attributes.PatientComments, "Session"),
                new AbstractConditionalAttrDef.ContainsAssignmentRule(Attributes.StudyComments, "Session"),
                new AbstractConditionalAttrDef.EqualsRule(Attributes.PatientID)
        });

        private final String label;
        private final Class<? extends LabelAttrRuleBuilder> clazz;
        private final AbstractConditionalAttrDef.Rule[] defaultRules;

        LabelType(final String label, final Class<? extends LabelAttrRuleBuilder> clazz,
                  AbstractConditionalAttrDef.Rule[] defaultRules) {
            this.label = label;
            this.clazz = clazz;
            this.defaultRules = defaultRules;
        }

        public String getLabel() {
            return label;
        }

        public Class<? extends LabelAttrRuleBuilder> getClazz() {
            return clazz;
        }

        public AbstractConditionalAttrDef.Rule[] getDefaultRules() {
            return defaultRules;
        }
    }

    public static abstract class SubjectLabelAttrRuleBuilder extends LabelAttrRuleBuilder { }
    public static abstract class SessionLabelAttrRuleBuilder extends LabelAttrRuleBuilder { }
}
