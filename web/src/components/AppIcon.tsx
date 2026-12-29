import React, { useEffect, useId, useRef } from 'react';
import { X } from 'lucide-react';

export function VadePlanLogo({ size = 40 }: { size?: number }) {
  const rawId = useId();
  const id = rawId.replace(/[^a-zA-Z0-9_-]/g, '');
  const clipId = `vp-clip-${id}`;
  const bgId = `vp-bg-${id}`;
  const glowId = `vp-glow-${id}`;
  const shieldFillId = `vp-sf-${id}`;
  const shieldStrokeId = `vp-ss-${id}`;
  const checkStrokeId = `vp-cs-${id}`;
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 108 108"
      fill="none"
      aria-hidden="true"
      style={{ flexShrink: 0 }}
    >
      <defs>
        <clipPath id={clipId}>
          <rect width="108" height="108" rx="24" />
        </clipPath>
        <linearGradient id={bgId} x1="0" y1="0" x2="108" y2="108" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#07282B" />
          <stop offset="0.52" stopColor="#0F4C50" />
          <stop offset="1" stopColor="#196E72" />
        </linearGradient>
        <radialGradient id={glowId} cx="54" cy="48" r="42" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#2DD4BF" stopOpacity="0.19" />
          <stop offset="1" stopColor="#2DD4BF" stopOpacity="0" />
        </radialGradient>
        <linearGradient id={shieldFillId} x1="29" y1="23" x2="79" y2="84" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#FFFFFF" stopOpacity="0.1" />
          <stop offset="1" stopColor="#10B981" stopOpacity="0.04" />
        </linearGradient>
        <linearGradient id={shieldStrokeId} x1="29" y1="23" x2="79" y2="84" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#FFFDF5" />
          <stop offset="1" stopColor="#F5C451" />
        </linearGradient>
        <linearGradient id={checkStrokeId} x1="39" y1="65" x2="70" y2="39" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#34D399" />
          <stop offset="1" stopColor="#FDE68A" />
        </linearGradient>
      </defs>
      <g clipPath={`url(#${clipId})`}>
        <rect width="108" height="108" fill={`url(#${bgId})`} />
        <path d="M0,0 L72,0 L28,108 L0,108 Z" fill="#FFFFFF" fillOpacity="0.095" />
        <circle cx="54" cy="48" r="42" fill={`url(#${glowId})`} />
        <path
          d="M54,23 C65,27.2 74,28.5 79,29.3 L79,51 C79,66.2 68.4,77.6 54,84 C39.6,77.6 29,66.2 29,51 L29,29.3 C34,28.5 43,27.2 54,23 Z"
          fill={`url(#${shieldFillId})`}
          stroke={`url(#${shieldStrokeId})`}
          strokeWidth="3.2"
        />
        <path
          d="M39.5,47.5 L51.5,64.5 L69.5,39.5"
          fill="none"
          stroke={`url(#${checkStrokeId})`}
          strokeWidth="7.5"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        <circle cx="71.5" cy="33" r="4.2" fill="#F5C451" />
      </g>
    </svg>
  );
}

interface ModalDialogProps {
  open: boolean;
  onClose: () => void;
  title: string;
  children: React.ReactNode;
  footer?: React.ReactNode;
  variant?: 'modal' | 'drawer';
}

export function ModalDialog({
  open,
  onClose,
  title,
  children,
  footer,
  variant = 'modal',
}: ModalDialogProps) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    if (open && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    const handleClose = () => onClose();
    dialog.addEventListener('close', handleClose);

    // Fallback light-dismiss for browsers without native closedby support
    const handleClick = (event: MouseEvent) => {
      if ('closedBy' in HTMLDialogElement.prototype) return;
      if (event.target !== dialog) return;
      const rect = dialog.getBoundingClientRect();
      const inside =
        rect.top <= event.clientY &&
        event.clientY <= rect.top + rect.height &&
        rect.left <= event.clientX &&
        event.clientX <= rect.left + rect.width;
      if (!inside) dialog.close();
    };
    dialog.addEventListener('click', handleClick);

    return () => {
      dialog.removeEventListener('close', handleClose);
      dialog.removeEventListener('click', handleClick);
    };
  }, [onClose]);

  return (
    <dialog
      ref={ref}
      className={variant === 'drawer' ? 'vade-drawer' : 'vade-dialog'}
      aria-labelledby={titleId}
      {...({ closedby: 'any' } as Record<string, string>)}
    >
      <div className="dialog-header">
        <h2 id={titleId} className="dialog-title">
          {title}
        </h2>
        <button
          type="button"
          className="icon-btn icon-btn-sm"
          onClick={() => ref.current?.close()}
          aria-label="Kapat"
        >
          <X size={18} />
        </button>
      </div>
      <div className="dialog-body">{children}</div>
      {footer ? <div className="dialog-footer">{footer}</div> : null}
    </dialog>
  );
}
