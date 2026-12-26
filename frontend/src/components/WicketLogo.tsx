/** The ball hitting the stumps. The drawing is the moment after the hit; the CSS plays the run-up to it. */
export default function WicketLogo() {
  return (
    <svg className="size-10 shrink-0" viewBox="0 0 64 64" aria-hidden="true">
      <circle cx="32" cy="32" r="32" fill="var(--color-grass)" />
      <g fill="#fff">
        <rect x="17.5" y="30" width="5" height="26" rx="2.5" />
        <rect className="wicket-middle" x="29.5" y="30" width="5" height="26" rx="2.5" />
        <rect x="41.5" y="30" width="5" height="26" rx="2.5" />
        <rect className="wicket-bail wicket-bail-left" x="19" y="26.5" width="12" height="3.5" rx="1.75" />
        <rect className="wicket-bail wicket-bail-right" x="33" y="26.5" width="12" height="3.5" rx="1.75" />
      </g>
      <g className="wicket-ball">
        <circle cx="32" cy="11.5" r="8" fill="var(--color-bad)" stroke="#fff" strokeWidth="1.5" />
        <path d="M27 7Q34 9.5 36.5 16.5M29.5 5.5Q36.5 8 38.5 14" fill="none" stroke="#fff" strokeDasharray="2 1" />
      </g>
    </svg>
  )
}
