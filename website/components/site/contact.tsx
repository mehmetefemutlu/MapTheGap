import { ArrowUpRight } from 'lucide-react'
import { project, team } from '@/lib/site-data'
import { Reveal } from './reveal'

export function Contact() {
  return (
    <footer id="contact" className="scroll-mt-16 bg-asphalt text-asphalt-foreground">
      <div className="mx-auto flex max-w-6xl flex-col gap-12 px-5 py-20 md:py-28">
        <Reveal className="flex flex-col gap-6">
          <p className="font-mono text-xs uppercase tracking-widest text-primary">Contact</p>
          <h2 className="max-w-3xl text-4xl font-extrabold leading-tight tracking-tight text-balance md:text-6xl">
            Interested in our project? Get in touch.
          </h2>
        </Reveal>

        <Reveal delay={150}>
          <ul className="flex flex-col">
            {team.map((member) => (
              <li key={member.email} className="border-t border-asphalt-foreground/15 last:border-b">
                <a
                  href={`mailto:${member.email}`}
                  className="group flex flex-col gap-1 py-5 transition-colors hover:text-primary sm:flex-row sm:items-center sm:justify-between sm:gap-6"
                >
                  <span className="text-lg font-semibold">{member.name}</span>
                  <span className="flex items-center gap-2 break-all font-mono text-sm text-asphalt-foreground/70 transition-colors group-hover:text-primary">
                    {member.email}
                    <ArrowUpRight
                      className="size-4 shrink-0 transition-transform group-hover:-translate-y-0.5 group-hover:translate-x-0.5"
                      aria-hidden="true"
                    />
                  </span>
                </a>
              </li>
            ))}
          </ul>
        </Reveal>

        <div className="flex flex-col justify-between gap-2 font-mono text-xs text-asphalt-foreground/60 sm:flex-row">
          <span>{`© ${new Date().getFullYear()} ${project.name} Team · Bilkent University`}</span>
          <span>{project.tagline}</span>
        </div>
      </div>
    </footer>
  )
}
