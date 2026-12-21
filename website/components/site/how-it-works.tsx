import Image from 'next/image'
import { pipeline } from '@/lib/site-data'
import { Reveal } from './reveal'
import { SectionHeading } from './section-heading'

export function HowItWorks() {
  return (
    <section id="how-it-works" className="scroll-mt-16 bg-asphalt py-20 text-asphalt-foreground md:py-28">
      <div className="mx-auto flex max-w-6xl flex-col gap-14 px-5">
        <SectionHeading
          inverted
          eyebrow="How it works"
          title="From everyday journeys to a road-quality map."
          description="The prototype already detects hazards and scores single frames on the phone. Shared records, audio warnings, surface classification, and segment-level condition come next."
        />

        <div className="grid items-start gap-12 lg:grid-cols-2">
          <ol className="relative flex flex-col">
            <span
              aria-hidden="true"
              className="absolute left-5 top-2 bottom-2 w-px border-l-2 border-dashed border-asphalt-foreground/25"
            />
            {pipeline.map((step, i) => (
              <Reveal as="li" key={step.title} delay={i * 140} className="relative flex gap-6 pb-10 last:pb-0">
                <span className="relative z-10 flex size-10 shrink-0 items-center justify-center rounded-full bg-primary font-mono text-sm font-bold text-primary-foreground">
                  {i + 1}
                </span>
                <div className="flex flex-col gap-2 pt-1.5">
                  <h3 className="text-xl font-bold">{step.title}</h3>
                  <p className="leading-relaxed text-asphalt-foreground/70">{step.description}</p>
                </div>
              </Reveal>
            ))}
          </ol>

          <Reveal delay={200} className="lg:sticky lg:top-24">
            <div className="group relative aspect-[4/3] overflow-hidden rounded-lg border border-asphalt-foreground/15">
              <Image
                src="/images/map-quality-hero.png"
                alt="Illustrative road map with color-coded segments representing different surface conditions"
                fill
                sizes="(min-width: 1024px) 560px, 100vw"
                className="object-cover transition-transform duration-[1.5s] ease-out group-hover:scale-105"
              />
              <div className="absolute inset-x-0 bottom-0 bg-gradient-to-t from-asphalt/95 via-asphalt/70 to-transparent p-5 pt-16 sm:p-6 sm:pt-20">
                <p className="font-mono text-[10px] uppercase tracking-widest text-primary">Map quality is the outcome</p>
                <p className="mt-2 max-w-md text-lg font-semibold leading-snug text-asphalt-foreground sm:text-xl">
                  Surface type, segment condition, and individual hazards stay distinct on the map.
                </p>
              </div>
            </div>
          </Reveal>
        </div>
      </div>
    </section>
  )
}
