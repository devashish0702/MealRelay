import { useEffect, useState } from 'react';
import { CheckCircle2, XCircle } from 'lucide-react';
import { adminApi } from '../../api/adminApi';
import { AlertBanner, Button, Modal, Textarea } from '../../components/ui';
import { formatEnumLabel } from '../../utils/formatters';

export function VerificationDecisionModal({ target, onClose, onCompleted }) {
  const [reason, setReason] = useState('');
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    setReason('');
    setError(null);
  }, [target]);

  if (!target) return null;

  const isApprove = target.action === 'APPROVE';

  const handleConfirm = async (e) => {
    e.preventDefault();
    setError(null);
    if (!isApprove) {
      const trimmed = reason.trim();
      if (!trimmed) {
        setError('Rejection reason is required.');
        return;
      }
      if (trimmed.length > 500) {
        setError('Rejection reason must be 500 characters or fewer.');
        return;
      }
    }

    setSubmitting(true);
    try {
      const result = isApprove
        ? await adminApi.approveVerification(target.targetType, target.targetId)
        : await adminApi.rejectVerification(target.targetType, target.targetId, reason);
      onCompleted?.(result, target);
      onClose?.();
    } catch (err) {
      setError(err.message || 'Unable to process verification decision');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      open={Boolean(target)}
      onClose={() => !submitting && onClose?.()}
      title={
        isApprove
          ? `Confirm ${formatEnumLabel(target.targetType)} Verification`
          : `Confirm ${formatEnumLabel(target.targetType)} Rejection`
      }
      subtitle={target.label}
      footer={
        <>
          <Button variant="secondary" size="sm" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            type="submit"
            form="verification-decision-form"
            variant={isApprove ? 'obsidian' : 'danger'}
            size="sm"
            loading={submitting}
            iconLeft={
              isApprove ? (
                <CheckCircle2 className="h-4 w-4" />
              ) : (
                <XCircle className="h-4 w-4" />
              )
            }
          >
            {isApprove ? 'Confirm Approval' : 'Confirm Rejection'}
          </Button>
        </>
      }
    >
      <form id="verification-decision-form" onSubmit={handleConfirm} className="space-y-4" noValidate>
        {error && <AlertBanner tone="danger" message={error} />}
        <AlertBanner
          tone={isApprove ? 'info' : 'warning'}
          message={
            isApprove
              ? `Approving "${target.label}" grants full platform permissions for this ${target.targetType.toLowerCase()} and appends an immutable audit log entry.`
              : `Rejecting "${target.label}" blocks platform operations until resolved and sends your reason to the applicant.`
          }
        />

        {!isApprove && (
          <Textarea
            id="verification-reject-reason"
            label="Rejection Reason"
            rows={3}
            maxLength={500}
            value={reason}
            onChange={(e) => {
              setReason(e.target.value);
              setError(null);
            }}
            placeholder="Specify missing registration details or permit mismatch..."
            required
          />
        )}
      </form>
    </Modal>
  );
}
