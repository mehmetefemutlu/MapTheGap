import { Map, ShieldCheck, Navigation } from 'lucide-react'
import { goals } from '@/lib/site-data'
import { Reveal } from './reveal'
import { SectionHeading } from './section-heading'

const icons = [Map, ShieldCheck, Navigation]

export function Goals() {
  return (
    <section id="goal" className="scroll-mt-16 py-20 md:py-28">
      <div className="mx-auto flex max-w-6xl flex-col gap-14 px-5">
        <SectionHeading
          eyebrow="Our goal"
          title="Help drivers understand the road ahead."
          description="The project aims to turn observations from everyday trips into a useful, shared picture of road-surface quality. Its prototype will evaluate how location accuracy, coverage, recency, and combined sensor evidence affect the map."
        />

        <div className="grid gap-px overflow-hidden rounded-lg border bg-border md:grid-cols-3">
          {goals.map((goal, i) => {
            const Icon = icons[i]
            return (
              <Reveal
                key={goal.title}
                delay={i * 120}
                className="group flex flex-col gap-5 bg-card p-8 transition-colors hover:bg-primary"
              >
                <Icon
                  className="size-6 transition-transform duration-500 group-hover:-rotate-12 group-hover:scale-110"
                  aria-hidden="true"
                />
                <h3 className="text-xl font-bold">{goal.title}</h3>
                <p className="leading-relaxed text-muted-foreground transition-colors group-hover:text-foreground">
                  {goal.description}
                </p>
              </Reveal>
            )
          })}
        </div>
      </div>
    </section>
  )
}
