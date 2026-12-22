import { ArrowDown, Files } from 'lucide-react'
import { RoadAnalysisPreview } from './detection-viewer'

const headline = ['A clearer', 'picture of', 'every road.']

export function Hero() {
  return (
    <section className="relative overflow-hidden pt-28 pb-16 md:pt-36 md:pb-24">
      <div className="mx-auto grid max-w-6xl items-center gap-12 px-5 lg:grid-cols-2 lg:gap-16">
        <div className="flex flex-col gap-8">
          <p
            className="animate-rise w-fit rounded-sm border border-foreground/20 px-2.5 py-1 font-mono text-xs uppercase tracking-widest text-muted-foreground"
            style={{ animationDelay: '0ms' }}
          >
            Road-surface quality mapping
          </p>

          <h1 className="text-5xl font-extrabold leading-[0.95] tracking-tight text-balance sm:text-6xl lg:text-7xl">
            {headline.map((word, i) => (
              <span key={word + i} className="inline-block overflow-hidden pb-1 align-bottom">
                <span
                  className={`animate-rise inline-block ${word === 'every road.' ? 'bg-primary px-2' : ''}`}
                  style={{ animationDelay: `${120 + i * 90}ms` }}
                >
                  {word}
                </span>
                {i < headline.length - 1 && <span>&nbsp;</span>}
              </span>
            ))}
          </h1>

          <p
            className="animate-rise max-w-md text-lg leading-relaxed text-muted-foreground text-pretty"
            style={{ animationDelay: '500ms' }}
          >
            MapTheGap explores how road images, GPS, and motion data can build a shared, segment-by-segment view of road condition—not just detect individual potholes.
          </p>

          <div
            className="animate-rise flex flex-wrap items-center gap-3"
            style={{ animationDelay: '650ms' }}
          >
            <a
              href="/#how-it-works"
              className="inline-flex h-12 items-center gap-2 rounded-md bg-foreground px-6 font-semibold text-background transition-transform hover:-translate-y-0.5"
            >
              How the map works
              <ArrowDown className="size-4" aria-hidden="true" />
            </a>
            <a
              href="/documents"
              className="inline-flex h-12 items-center gap-2 rounded-md border-2 border-foreground px-5 font-semibold transition-colors hover:bg-primary"
            >
              Project documents
              <Files className="size-4" aria-hidden="true" />
            </a>
          </div>
        </div>

        <div className="animate-rise" style={{ animationDelay: '260ms' }}>
          <RoadAnalysisPreview />
        </div>
      </div>
    </section>
  )
}
