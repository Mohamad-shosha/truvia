import { useEffect, useRef, useState } from 'react';
import Alert from '../Alert';
import Button from '../Button';
import { CATEGORIES, LEVEL_LABELS, STATUSES, STATUS_LABELS, TREATMENTS, TREATMENT_LABELS, levelOf } from '../../utils/risk';

const EMPTY = {
  title: '', description: '', category: '', detectionSource: '', threatSource: '', affectedAsset: '', vulnerabilityRef: '',
  businessService: '', owner: '', likelihood: '', impact: '', existingControls: '', controlEffectiveness: '', residualLikelihood: '', residualImpact: '',
  withinAppetite: '', estimatedFinancialExposure: '', treatment: '', actionPlanId: '', mitigationSummary: '', actionOwner: '',
  treatmentDueDate: '', status: '', reviewFrequency: '', nextReviewDate: '', notes: '',
};
const LIKELIHOOD = [[1,'1 – Rare'],[2,'2 – Unlikely'],[3,'3 – Possible'],[4,'4 – Likely'],[5,'5 – Almost Certain']];
const IMPACT = [[1,'1 – Minimal'],[2,'2 – Minor'],[3,'3 – Moderate'],[4,'4 – Major'],[5,'5 – Severe']];
const EFFECTIVENESS = [['','Choose effectiveness'],['EFFECTIVE','Effective'],['PARTIALLY_EFFECTIVE','Partially Effective'],['INEFFECTIVE','Ineffective']];
const REVIEW = [['','Choose review frequency'],['WEEKLY','Weekly'],['BI_WEEKLY','Bi-Weekly'],['MONTHLY','Monthly'],['QUARTERLY','Quarterly'],['SEMI_ANNUALLY','Semi-Annually'],['ANNUALLY','Annually']];

function Field({ id, label, error, wide, children }) {
  return <div className={`field${wide ? ' rr-form__full' : ''}`}><label htmlFor={id} className="field__label">{label}</label>{children}{error && <span className="field__error">{error}</span>}</div>;
}
function ScoreBadge({ score }) { if (!score) return <span className="rr-level rr-level--none">Not selected</span>; const level = levelOf(score); return <span className={`rr-level rr-level--${level.toLowerCase()}`}>{score} – {LEVEL_LABELS[level]}</span>; }

/** Create / edit a risk in the Figma sectioned form. */
export default function RiskFormModal({ risk, canEdit, onClose, onSave, onDelete }) {
  const [values, setValues] = useState(() => risk ? { ...EMPTY, ...risk, description: risk.description || '', detectionSource: risk.detectionSource || '', threatSource: risk.threatSource || '', affectedAsset: risk.affectedAsset || '', vulnerabilityRef: risk.vulnerabilityRef || '', existingControls: risk.existingControls || '', controlEffectiveness: risk.controlEffectiveness || '', withinAppetite: risk.withinAppetite == null ? '' : String(risk.withinAppetite), estimatedFinancialExposure: risk.estimatedFinancialExposure ?? '', actionPlanId: risk.actionPlanId || '', mitigationSummary: risk.mitigationSummary || '', actionOwner: risk.actionOwner || '', treatmentDueDate: risk.treatmentDueDate || '', reviewFrequency: risk.reviewFrequency || '', nextReviewDate: risk.nextReviewDate || '', notes: risk.notes || '' } : EMPTY);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [busy, setBusy] = useState(false);
  const firstField = useRef(null);
  useEffect(() => { firstField.current?.focus(); const onKey = (e) => e.key === 'Escape' && !busy && onClose(); window.addEventListener('keydown', onKey); return () => window.removeEventListener('keydown', onKey); }, [busy, onClose]);
  const set = (field) => (v) => setValues((s) => ({ ...s, [field]: v?.target ? v.target.value : v }));
  const inherent = values.likelihood * values.impact;
  const residual = values.residualLikelihood * values.residualImpact;
  const readOnly = !canEdit || busy;
  const input = (id, field, props = {}) => <input id={id} className="text-input" value={values[field]} onChange={set(field)} disabled={readOnly} aria-invalid={!!errors[field]} {...props} />;
  const area = (id, field, rows = 3) => <textarea id={id} className="text-input text-input--area" rows={rows} value={values[field]} onChange={set(field)} disabled={readOnly} maxLength={2000} />;
  const select = (id, field, options) => <select id={id} className="select-input" value={values[field]} onChange={set(field)} disabled={readOnly}>{options.map(([v, label]) => <option key={v} value={v}>{label}</option>)}</select>;

  function validate() {
    const e = {};
    if (!values.title.trim()) e.title = 'Title is required';
    if (!values.category) e.category = 'Choose a category';
    if (!values.businessService.trim()) e.businessService = 'Business service is required';
    if (!values.owner.trim()) e.owner = 'Owner is required';
    if (!values.likelihood) e.likelihood = 'Choose likelihood';
    if (!values.impact) e.impact = 'Choose impact';
    if (!values.residualLikelihood) e.residualLikelihood = 'Choose residual likelihood';
    if (!values.residualImpact) e.residualImpact = 'Choose residual impact';
    if (!values.treatment) e.treatment = 'Choose a response strategy';
    if (!values.status) e.status = 'Choose a risk status';
    if (inherent && residual > inherent) e.residual = 'Residual risk cannot be higher than inherent risk';
    setErrors(e); return !Object.keys(e).length;
  }
  async function submit(e) {
    e.preventDefault(); setServerError(''); if (!validate()) return; setBusy(true);
    try {
      await onSave({
        title: values.title, description: values.description, category: values.category, detectionSource: values.detectionSource || null,
        threatSource: values.threatSource || null, affectedAsset: values.affectedAsset || null, vulnerabilityRef: values.vulnerabilityRef || null,
        businessService: values.businessService, owner: values.owner, likelihood: Number(values.likelihood), impact: Number(values.impact),
        existingControls: values.existingControls || null, controlEffectiveness: values.controlEffectiveness || null,
        residualLikelihood: Number(values.residualLikelihood), residualImpact: Number(values.residualImpact),
        withinAppetite: values.withinAppetite === '' ? null : values.withinAppetite === 'true',
        estimatedFinancialExposure: values.estimatedFinancialExposure === '' ? null : Number(values.estimatedFinancialExposure),
        treatment: values.treatment, actionPlanId: values.actionPlanId || null, mitigationSummary: values.mitigationSummary || null,
        actionOwner: values.actionOwner || null, treatmentDueDate: values.treatmentDueDate || null, status: values.status,
        reviewFrequency: values.reviewFrequency || null, nextReviewDate: values.nextReviewDate || null, notes: values.notes || null,
      });
    } catch (err) { setServerError(err.message || 'The risk could not be saved.'); setBusy(false); }
  }

  return (
    <div className="modal-overlay" role="dialog" aria-modal="true" aria-labelledby="risk-modal-title">
      <form className="modal-card rr-form-modal" onSubmit={submit} noValidate>
        <div className="modal-card__header"><div><h2 id="risk-modal-title" className="card__title">{risk ? 'Edit The Risk' : 'New Risk'}</h2><p className="muted rr-form-subtitle">Log cyber threat vector, assess scores, controls, and remediation milestones.</p></div><button type="button" className="link-btn modal-close" aria-label="Close" onClick={onClose} disabled={busy}>&times;</button></div>
        {serverError && <Alert>{serverError}</Alert>}
        <section className="rr-form-section"><h3>1. Risk Identification &amp; Threat Vector</h3><div className="rr-form-grid">
          <Field id="risk-category" label="Domain / Category" error={errors.category}>{select('risk-category', 'category', [['', 'Choose category'], ...[...new Set([...CATEGORIES, values.category].filter(Boolean))].map((c) => [c, c])])}</Field>
          <Field id="risk-owner" label="Risk Owner" error={errors.owner}>{input('risk-owner', 'owner', { maxLength: 120 })}</Field>
          <Field id="risk-title" label="Risk Title" error={errors.title} wide><input id="risk-title" ref={firstField} className="text-input" value={values.title} onChange={set('title')} disabled={readOnly} maxLength={200} aria-invalid={!!errors.title} /></Field>
          <Field id="risk-asset" label="Affected Asset">{input('risk-asset', 'affectedAsset', { maxLength: 200 })}</Field>
          <Field id="risk-threat" label="Threat Source">{input('risk-threat', 'threatSource', { maxLength: 200 })}</Field>
          <Field id="risk-detection" label="Detection Source">{input('risk-detection', 'detectionSource', { maxLength: 200 })}</Field><span aria-hidden="true" />
          <Field id="risk-description" label="Risk Description & Threat Vector" wide>{area('risk-description', 'description')}</Field>
          <Field id="risk-service" label="Business Service" error={errors.businessService}>{input('risk-service', 'businessService', { maxLength: 120 })}</Field>
          <Field id="risk-vuln" label="Vulnerability Ref">{input('risk-vuln', 'vulnerabilityRef', { maxLength: 80 })}</Field>
        </div></section>

        <section className="rr-form-section"><div className="rr-form-section__head"><h3>2. Inherent Risk Assessment</h3><span className="rr-form-score-label">Inherent Score <ScoreBadge score={inherent} /></span></div><div className="rr-form-grid">
          <Field id="risk-likelihood" label="Inherent Likelihood (1–5)" error={errors.likelihood}><select id="risk-likelihood" className="select-input" aria-label="Likelihood" value={values.likelihood} onChange={(e) => set('likelihood')(e.target.value ? Number(e.target.value) : '')} disabled={readOnly}><option value="">Choose likelihood</option>{LIKELIHOOD.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></Field>
          <Field id="risk-impact" label="Inherent Impact (1–5)" error={errors.impact}><select id="risk-impact" className="select-input" aria-label="Impact" value={values.impact} onChange={(e) => set('impact')(e.target.value ? Number(e.target.value) : '')} disabled={readOnly}><option value="">Choose impact</option>{IMPACT.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></Field>
        </div></section>

        <section className="rr-form-section"><div className="rr-form-section__head"><h3>3. Existing Controls &amp; Residual Risk</h3><span className="rr-form-score-label">Residual Score <ScoreBadge score={residual} /></span></div><div className="rr-form-grid">
          <Field id="risk-controls" label="Existing Controls" wide>{area('risk-controls', 'existingControls', 2)}</Field>
          <Field id="risk-effectiveness" label="Control Effectiveness">{select('risk-effectiveness', 'controlEffectiveness', EFFECTIVENESS)}</Field>
          <Field id="risk-res-likelihood" label="Residual Likelihood (1–5)" error={errors.residualLikelihood}><select id="risk-res-likelihood" className="select-input" aria-label="Likelihood" value={values.residualLikelihood} onChange={(e) => set('residualLikelihood')(e.target.value ? Number(e.target.value) : '')} disabled={readOnly}><option value="">Choose residual likelihood</option>{LIKELIHOOD.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></Field>
          <Field id="risk-res-impact" label="Residual Impact (1–5)" error={errors.residualImpact}><select id="risk-res-impact" className="select-input" aria-label="Impact" value={values.residualImpact} onChange={(e) => set('residualImpact')(e.target.value ? Number(e.target.value) : '')} disabled={readOnly}><option value="">Choose residual impact</option>{IMPACT.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></Field>
          <Field id="risk-appetite" label="Within Appetite?">{select('risk-appetite', 'withinAppetite', [['','Choose within appetite'],['true','Yes'],['false','No']])}</Field>
          {errors.residual && <span className="field__error rr-form__full">{errors.residual}</span>}
        </div></section>

        <section className="rr-form-section"><h3>4. Treatment &amp; Mitigation Plan</h3><div className="rr-form-grid">
          <Field id="risk-treatment" label="Response Strategy" error={errors.treatment}>{select('risk-treatment', 'treatment', [['', 'Choose response strategy'], ...TREATMENTS.map((t) => [t, TREATMENT_LABELS[t]])])}</Field>
          <Field id="risk-plan" label="Action Plan ID">{input('risk-plan', 'actionPlanId', { maxLength: 40 })}</Field>
          <Field id="risk-mitigation" label="Mitigation Action Plan / Summary" wide>{area('risk-mitigation', 'mitigationSummary')}</Field>
          <Field id="risk-action-owner" label="Action Owner">{input('risk-action-owner', 'actionOwner', { maxLength: 120 })}</Field>
          <Field id="risk-due" label="Target Date / Treatment Due Date">{input('risk-due', 'treatmentDueDate', { type: 'date' })}</Field>
          <Field id="risk-status" label="Risk Status" error={errors.status}>{select('risk-status', 'status', [['', 'Choose risk status'], ...STATUSES.map((s) => [s, STATUS_LABELS[s]])])}</Field>
          <Field id="risk-review" label="Review Frequency / Schedule">{select('risk-review', 'reviewFrequency', REVIEW)}</Field>
          <Field id="risk-notes" label="Notes / Comments" wide>{area('risk-notes', 'notes', 2)}</Field>
          <Field id="risk-next-review" label="Next Review Date">{input('risk-next-review', 'nextReviewDate', { type: 'date' })}</Field>
          <Field id="risk-exposure" label="Est. Financial Exposure">{input('risk-exposure', 'estimatedFinancialExposure', { type: 'number', min: '0', step: '0.01' })}</Field>
        </div></section>

        <div className="modal-actions">
          <span className="modal-actions__spacer" />
          <Button type="button" variant="secondary" onClick={onClose} disabled={busy}>{canEdit ? 'Cancel' : 'Close'}</Button>
          {canEdit && <Button type="submit" loading={busy} disabled={busy}>{risk ? 'Save Risk' : 'Add Risk'}</Button>}
        </div>
      </form>
    </div>
  );
}
