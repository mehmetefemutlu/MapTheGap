import { Mail } from 'lucide-react'
import { team } from '@/lib/site-data'
import { Reveal } from './reveal'
import { SectionHeading } from './section-heading'

function initials(name: string) {
  const parts = name.split(' ')
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toLocaleUpperCase('tr-TR')
}

export function Team() {
  return (
    <section id="team" className="scroll-mt-16 border-t py-20 md:py-28">
      <div className="mx-auto flex max-w-6xl flex-col gap-14 px-5">
        <SectionHeading
          eyebrow="Team"
          title="Five people, one goal."
          description="We are a team of five Bilkent University students working together on every stage of the project, from data collection to field testing."
        />

        <ul className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-5">
          {team.map((member, i) => (
            <Reveal
              as="li"
              key={member.email}
              delay={i * 100}
              className="group flex flex-col gap-5 rounded-lg border bg-card p-6 transition-all duration-300 hover:-translate-y-1.5 hover:border-foreground hover:shadow-xl"
            >
              <div className="relative w-fit">
                <div
                  aria-hidden="true"
                  className="flex size-16 items-center justify-center rounded-md bg-asphalt font-mono text-xl font-bold text-asphalt-foreground transition-colors duration-300 group-hover:bg-primary group-hover:text-primary-foreground"
                >
                  {initials(member.name)}
                </div>
                <span
                  aria-hidden="true"
                  className="absolute -inset-1.5 rounded-md border-2 border-primary opacity-0 transition-all duration-300 group-hover:opacity-100"
                />
              </div>
              <h3 className="text-lg font-bold leading-tight text-balance">{member.name}</h3>
              <a
                href={`mailto:${member.email}`}
                className="mt-auto flex items-start gap-2 font-mono text-xs leading-relaxed text-muted-foreground transition-colors hover:text-foreground"
              >
                <Mail className="mt-0.5 size-3.5 shrink-0" aria-hidden="true" />
                <span className="flex min-w-0 flex-col">
                  <span className="truncate">{member.email.split('@')[0]}</span>
                  <span className="truncate">{`@${member.email.split('@')[1]}`}</span>
                </span>
              </a>
            </Reveal>
          ))}
        </ul>
      </div>
    </section>
  )
}
