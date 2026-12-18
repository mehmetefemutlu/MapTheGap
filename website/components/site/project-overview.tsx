import { MapPin, Layers3, Gauge, Clock3, Smartphone, Volume2 } from 'lucide-react'
import { Reveal } from './reveal'
import { SectionHeading } from './section-heading'

const outputs = [
  { icon: MapPin, title: 'Individual hazards', text: 'Point observations for potholes or bumps, with an estimated location and time of observation.' },
  { icon: Layers3, title: 'Road-surface type', text: 'The predominant material on a road segment, such as asphalt or gravel—separate from its condition.' },
  { icon: Gauge, title: 'Segment condition', text: 'A broader estimate of surface evenness and physical condition, informed by observations across a road stretch.' },
  { icon: Clock3, title: 'Coverage and recency', text: 'Observation age and coverage matter. Segments with too little evidence should remain unassessed rather than appear certain.' },
]

export function ProjectOverview() {
  return (
    <section id="about" className="scroll-mt-16 border-y border-border/60 bg-muted/25 py-20 md:py-28">
      <div className="mx-auto flex max-w-6xl flex-col gap-14 px-5">
        <SectionHeading
          eyebrow="The MapTheGap system"
          title="One map. Three distinct road signals."
          description="MapTheGap is a mobile project exploring how road imagery, GPS, and optional motion-sensor evidence can map both individual hazards and the quality of road segments over time."
        />

        <div className="grid gap-4 sm:grid-cols-2">
          {outputs.map((output, index) => {
            const Icon = output.icon
            return (
              <Reveal key={output.title} delay={index * 90} className="flex gap-5 rounded-lg border border-border bg-card p-6 md:p-8">
                <div className="flex size-11 shrink-0 items-center justify-center rounded-full bg-primary/10 text-primary">
                  <Icon className="size-5" aria-hidden="true" />
                </div>
                <div className="space-y-2">
                  <h3 className="font-bold">{output.title}</h3>
                  <p className="text-sm leading-relaxed text-muted-foreground">{output.text}</p>
                </div>
              </Reveal>
            )
          })}
        </div>

        <Reveal className="rounded-lg border-l-2 border-primary bg-card p-6 md:p-8">
          <p className="max-w-4xl text-lg leading-relaxed text-muted-foreground md:text-xl">
            A pothole’s location, the road’s surface material, and a segment’s overall condition answer different questions. The project keeps these outputs distinct and makes room for an “unassessed” state when there is not enough recent, reliable data.
          </p>
        </Reveal>

        <div className="grid gap-4 md:grid-cols-2">
          <Reveal className="flex gap-4 rounded-lg border border-border bg-background p-5">
            <Smartphone className="mt-1 size-5 shrink-0 text-primary" aria-hidden="true" />
            <div>
              <h3 className="font-bold">Contribution mode</h3>
              <p className="mt-1 text-sm leading-relaxed text-muted-foreground">Road observations from regular journeys can contribute images, location, time, and—where useful—motion evidence.</p>
            </div>
          </Reveal>
          <Reveal delay={100} className="flex gap-4 rounded-lg border border-border bg-background p-5">
            <Volume2 className="mt-1 size-5 shrink-0 text-primary" aria-hidden="true" />
            <div>
              <h3 className="font-bold">Warning-only mode</h3>
              <p className="mt-1 text-sm leading-relaxed text-muted-foreground">Users can consult previously collected map records and receive location-based audio warnings near known hazards.</p>
            </div>
          </Reveal>
        </div>
      </div>
    </section>
  )
}
