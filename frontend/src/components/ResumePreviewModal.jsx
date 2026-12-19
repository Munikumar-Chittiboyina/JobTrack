import { useEffect, useMemo } from 'react';
import { downloadPdfBlob } from '../api/resumeApi.js';
import { CloseIcon } from './Icons.jsx';

export function ResumePreviewModal({
  blob,
  fileName = 'resume.pdf',
  onClose,
}) {
  const previewUrl = useMemo(() => {
    if (!blob) return null;
    const pdfBlob =
      blob.type === 'application/pdf' ? blob : new Blob([blob], { type: 'application/pdf' });
    return URL.createObjectURL(pdfBlob);
  }, [blob]);

  useEffect(() => {
    return () => {
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
      }
    };
  }, [previewUrl]);

  useEffect(() => {
    if (!previewUrl) return;
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [previewUrl, onClose]);

  if (!blob || !previewUrl) return null;

  return (
    <div
      className="modal-overlay"
      role="dialog"
      aria-modal="true"
      aria-labelledby="resume-preview-title"
      style={{ zIndex: 70 }}
      onClick={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <div className="modal-panel resume-preview-modal">
        <div className="modal-header">
          <div>
            <h2 id="resume-preview-title" className="modal-title">
              Resume Preview
            </h2>
            <p className="modal-subtitle">{fileName}</p>
          </div>
          <button
            type="button"
            className="icon-btn"
            onClick={onClose}
            aria-label="Close resume preview"
          >
            <CloseIcon size={18} />
          </button>
        </div>

        <div className="resume-preview-body">
          <iframe
            src={previewUrl}
            title={`PDF preview of ${fileName}`}
            className="resume-preview-frame"
          />
          <p className="resume-preview-fallback">
            If your browser does not display the embedded PDF above, use{' '}
            <a href={previewUrl} target="_blank" rel="noopener noreferrer">
              Open in New Tab
            </a>{' '}
            or click <strong>Download Resume</strong> below.
          </p>
        </div>

        <div className="modal-footer" style={{ flexWrap: 'wrap' }}>
          <a
            href={previewUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="btn btn-secondary"
          >
            Open in New Tab
          </a>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => downloadPdfBlob(blob, fileName)}
          >
            Download Resume
          </button>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            Close
          </button>
        </div>
      </div>
    </div>
  );
}
