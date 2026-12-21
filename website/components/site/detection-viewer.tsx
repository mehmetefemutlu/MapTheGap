import Image from 'next/image'
import { ScanLine } from 'lucide-react'
import { heroAnalysis } from '@/lib/site-data'

const { width, height, detections, flags, score, rating, latency } = heroAnalysis

const TAG_HEIGHT = 11

function Detection({ box, confidence, tag, compact }: (typeof detections)[number]) {
  const [x1, y1, x2, y2] = box
  const label = compact ? confidence.toFixed(2) : `Pothole ${confidence.toFixed(2)}`
  const tagWidth = compact ? 21 : 56
  const [tagX, tagY] = {
    above: [x1, y1 - TAG_HEIGHT],
    below: [x1, y2],
    right: [x2, y1],
  }[tag]

  return (
    <g>
      <rect
        x={x1}
        y={y1}
        width={x2 - x1}
        height={y2 - y1}
        fill="none"
        className="stroke-red-600"
        strokeWidth={2}
        vectorEffect="non-scaling-stroke"
      />
      <rect x={tagX} y={tagY} width={tagWidth} height={TAG_HEIGHT} rx={1.5} className="fill-red-600" />
      <text x={tagX + tagWidth / 2} y={tagY + 8.2} textAnchor="middle" className="fill-white text-[8px] font-bold">
        {label}
      </text>
    </g>
  )
}

export function RoadAnalysisPreview() {
  return (
    <figure className="relative overflow-hidden rounded-lg border-2 border-asphalt bg-asphalt text-asphalt-foreground shadow-2xl">
      <div className="relative w-full" style={{ aspectRatio: `${width} / ${height}` }}>
        <Image
          src="/images/road-analysis-hero.jpg"
          alt={`Damaged street analyzed by the MapTheGap prototype: the driver's own lane is tinted green and ${detections.length} potholes are outlined in red`}
          fill
          priority
          sizes="(min-width: 1024px) 560px, 100vw"
          className="object-cover"
        />
        <svg viewBox={`0 0 ${width} ${height}`} className="absolute inset-0 size-full" aria-hidden="true">
          {detections.map((detection) => (
            <Detection key={detection.box.join()} {...detection} />
          ))}
        </svg>
        <div className="absolute left-3 top-3 flex items-center gap-2 rounded-sm border border-asphalt-foreground/20 bg-asphalt/90 px-2.5 py-1.5 font-mono text-[10px] uppercase tracking-wider shadow-lg sm:left-4 sm:top-4 sm:text-xs">
          <ScanLine className="size-3.5 text-primary" aria-hidden="true" />
          Prototype output
        </div>
      </div>

      <div className="flex flex-col gap-4 p-4 sm:p-5">
        <div className="flex items-center gap-4 sm:gap-5">
          <p className="text-5xl font-extrabold leading-none tracking-tight sm:text-6xl">
            {score}
            <span className="sr-only"> out of 100</span>
          </p>
          <div>
            <p className="font-mono text-[10px] uppercase tracking-widest text-asphalt-foreground/65 sm:text-xs">Road quality</p>
            <p className="mt-0.5 text-lg font-bold text-red-400">{rating}</p>
          </div>
          <div className="ml-auto text-right font-mono">
            <p className="text-base font-bold sm:text-lg">{latency}</p>
            <p className="text-[10px] text-asphalt-foreground/65 sm:text-xs">single frame, PC</p>
          </div>
        </div>

        <div className="h-2 overflow-hidden rounded-full bg-asphalt-foreground/20" aria-hidden="true">
          <div className="h-full rounded-full bg-red-600" style={{ width: `${score}%` }} />
        </div>

        <ul className="flex flex-wrap gap-2 text-xs font-semibold">
          <li className="rounded-md border border-red-500/70 bg-red-600/30 px-2.5 py-1.5">{detections.length} potholes in own lane</li>
          {flags.map((flag) => (
            <li key={flag} className="rounded-md border border-red-500/70 bg-red-600/30 px-2.5 py-1.5">{flag}</li>
          ))}
        </ul>
      </div>

      <figcaption className="border-t border-asphalt-foreground/10 px-4 py-3 font-mono text-[10px] leading-relaxed text-asphalt-foreground/70 sm:px-5 sm:text-xs">
        Both models on one test photo. Green marks the driver&apos;s lane; box values are confidence. Results are estimates for this frame, not a rating of the whole road.
      </figcaption>
    </figure>
  )
}
