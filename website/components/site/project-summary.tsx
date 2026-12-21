import { ArrowRight, FileText } from 'lucide-react'
import { summaryAbstract, summaryFacts, summarySections } from '@/lib/site-data'
import { Reveal } from './reveal'
import { SectionHeading } from './section-heading'

export function ProjectSummary() {
  return (
    <section className="py-24 md:py-32">
      <div className="mx-auto flex max-w-6xl flex-col gap-14 px-5">
        <SectionHeading as="h1" eyebrow="MapTheGap at a glance" title="Project summary" />

        <Reveal className="rounded-lg border-l-2 border-primary bg-card p-6 md:p-8">
          <p className="max-w-4xl text-lg leading-relaxed md:text-xl">{summaryAbstract}</p>
        </Reveal>

        <Reveal>
          <dl className="grid gap-px overflow-hidden rounded-lg border bg-border sm:grid-cols-2 lg:grid-cols-4">
            {summaryFacts.map((fact) => (
              <div key={fact.label} className="flex flex-col gap-1 bg-card p-5">
                <dt className="font-mono text-[10px] uppercase tracking-widest text-muted-foreground">{fact.label}</dt>
                <dd className="font-semibold">{fact.value}</dd>
              </div>
            ))}
          </dl>
        </Reveal>

        <div className="flex flex-col">
          {summarySections.map((section, index) => (
            <Reveal
              key={section.title}
              className="grid gap-4 border-t border-border py-10 md:grid-cols-[minmax(0,1fr)_minmax(0,2fr)] md:gap-10"
            >
              <div>
                <p className="font-mono text-xs text-muted-foreground">{String(index + 1).padStart(2, '0')}</p>
                <h2 className="mt-2 text-2xl font-extrabold tracking-tight md:text-3xl">{section.title}</h2>
              </div>
              <div className="flex flex-col gap-4 leading-relaxed text-muted-foreground">
                {section.paragraphs.map((paragraph) => (
                  <p key={paragraph}>{paragraph}</p>
                ))}
                {section.points ? (
                  <ul className="flex flex-col gap-3">
                    {section.points.map((point) => (
                      <li key={point} className="flex gap-3">
                        <span aria-hidden="true" className="mt-2.5 size-1.5 shrink-0 rounded-full bg-foreground" />
                        <span>{point}</span>
                      </li>
                    ))}
                  </ul>
                ) : null}
              </div>
            </Reveal>
          ))}
        </div>

        <Reveal className="flex flex-wrap gap-3 border-t border-border pt-10">
          <a
            href="/documents/mapthegap-analysis-requirements-report-december-2026.pdf"
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex h-12 items-center gap-2 rounded-md bg-foreground px-6 font-semibold text-background transition-transform hover:-translate-y-0.5"
          >
            Read the full report
            <FileText className="size-4" aria-hidden="true" />
          </a>
          <a
            href="/documents"
            className="inline-flex h-12 items-center gap-2 rounded-md border-2 border-foreground px-5 font-semibold transition-colors hover:bg-primary"
          >
            All project documents
            <ArrowRight className="size-4" aria-hidden="true" />
          </a>
        </Reveal>
      </div>
    </section>
  )
}
