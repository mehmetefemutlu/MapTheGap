import { models, techStack } from '@/lib/site-data'
import { Reveal } from './reveal'
import { SectionHeading } from './section-heading'

export function TechStack() {
  return (
    <section id="technology" className="scroll-mt-16 py-20 md:py-28">
      <div className="mx-auto flex max-w-6xl flex-col gap-14 px-5">
        <SectionHeading
          eyebrow="Technology and data"
          title="Two models read every frame."
          description="One model finds the damage, the other reads the road around it. Their combined output gives each frame a quality score, and the rest of the stack puts it on the phone and the map."
        />

        <div className="flex flex-col gap-3">
          <ul className="grid gap-3 md:grid-cols-2">
            {models.map((model, i) => (
              <Reveal
                as="li"
                key={model.name}
                delay={i * 80}
                className="flex flex-col rounded-lg border-2 border-asphalt bg-asphalt p-6 text-asphalt-foreground md:p-8"
              >
                <p className="text-sm font-semibold text-primary">{model.role}</p>
                <h3 className="mt-2 text-2xl font-extrabold tracking-tight md:text-3xl">{model.name}</h3>
                <p className="mt-3 flex-1 leading-relaxed text-asphalt-foreground/75">{model.detail}</p>
                <ul className="mt-6 flex flex-wrap gap-2" aria-label={`${model.name} outputs`}>
                  {model.outputs.map((output) => (
                    <li key={output} className="rounded-md border border-asphalt-foreground/25 px-2.5 py-1 text-sm">
                      {output}
                    </li>
                  ))}
                </ul>
              </Reveal>
            ))}
          </ul>
          <ul className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {techStack.map((tech, i) => (
              <Reveal
                as="li"
                key={tech.name}
                delay={i * 80}
                className="group relative overflow-hidden rounded-lg border-2 border-foreground bg-card p-6"
              >
                <span
                  aria-hidden="true"
                  className="absolute inset-0 origin-left scale-x-0 bg-primary transition-transform duration-500 ease-out group-hover:scale-x-100"
                />
                <h3 className="relative text-2xl font-extrabold tracking-tight">{tech.name}</h3>
                <p className="relative mt-2 text-muted-foreground transition-colors group-hover:text-foreground">
                  {tech.detail}
                </p>
              </Reveal>
            ))}
          </ul>
        </div>
      </div>
    </section>
  )
}
