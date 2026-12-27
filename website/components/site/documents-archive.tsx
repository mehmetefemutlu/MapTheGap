import { Download, ExternalLink, FileText } from 'lucide-react'
import { projectDocuments } from '@/lib/site-data'
import { Reveal } from './reveal'
import { SectionHeading } from './section-heading'

const meetingMinutes = projectDocuments.filter((document) => document.group === 'Meeting minutes')
const projectMaterials = projectDocuments.filter((document) => document.group === 'Project documents')
const presentations = projectDocuments.filter((document) => document.group === 'Presentations')
const logbooks = projectDocuments.filter((document) => document.group === 'Logbooks')

type ProjectDocument = (typeof projectDocuments)[number]

function DocumentCard({ document, index }: { document: ProjectDocument; index: number }) {
  const isPdf = document.format === 'PDF'

  return (
    <Reveal delay={index * 80} className="flex h-full flex-col rounded-lg border border-border bg-card p-6 transition-colors hover:border-foreground/50 md:p-7">
      <div className="flex items-start justify-between gap-4">
        <span className="inline-flex items-center gap-2 rounded-sm bg-primary/45 px-2.5 py-1 font-mono text-[10px] uppercase tracking-wide text-foreground">
          <FileText className="size-3.5" aria-hidden="true" />
          {document.category}
        </span>
        <span className="shrink-0 font-mono text-[10px] uppercase tracking-wider text-muted-foreground">{document.format}</span>
      </div>
      <time dateTime={document.dateTime} className="mt-5 font-mono text-xs text-muted-foreground">
        {document.date}
      </time>
      <h3 className="mt-2 text-xl font-bold leading-snug text-balance">{document.title}</h3>
      <p className="mt-3 flex-1 text-sm leading-relaxed text-muted-foreground">{document.summary}</p>
      <div className="mt-6 flex flex-wrap gap-3 border-t border-border pt-4">
        {isPdf ? (
          <a
            href={document.href}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex min-h-10 items-center gap-2 rounded-md bg-foreground px-4 text-sm font-semibold text-background transition-transform hover:-translate-y-0.5"
          >
            Open PDF <ExternalLink className="size-3.5" aria-hidden="true" />
          </a>
        ) : null}
        <a
          href={document.href}
          download
          className="inline-flex min-h-10 items-center gap-2 rounded-md border border-foreground/30 px-4 text-sm font-semibold transition-colors hover:bg-primary"
        >
          Download {document.format} <Download className="size-3.5" aria-hidden="true" />
        </a>
      </div>
    </Reveal>
  )
}

export function DocumentsArchive() {
  return (
    <section className="py-24 md:py-32">
      <div className="mx-auto flex max-w-6xl flex-col gap-16 px-5">
        <SectionHeading
          as="h1"
          eyebrow="MapTheGap archive"
          title="Project documents"
          description="Meeting records, project requirements, and supporting materials in one place. As the project grows, this archive can expand without crowding the homepage."
        />

        <section aria-labelledby="meeting-minutes-heading" className="flex flex-col gap-7">
          <div className="flex flex-wrap items-end justify-between gap-3 border-b border-border pb-4">
            <div>
              <p className="font-mono text-[10px] uppercase tracking-widest text-muted-foreground">{String(meetingMinutes.length).padStart(2, '0')} records</p>
              <h2 id="meeting-minutes-heading" className="mt-2 text-2xl font-extrabold tracking-tight md:text-3xl">Meeting minutes</h2>
            </div>
            <p className="max-w-sm text-sm text-muted-foreground">Full meeting names and dates are listed for quick reference.</p>
          </div>
          <div className="grid gap-4 md:grid-cols-2">
            {meetingMinutes.map((document, index) => (
              <DocumentCard key={document.href} document={document} index={index} />
            ))}
          </div>
        </section>

        <section aria-labelledby="project-materials-heading" className="flex flex-col gap-7">
          <div className="flex flex-wrap items-end justify-between gap-3 border-b border-border pb-4">
            <div>
              <p className="font-mono text-[10px] uppercase tracking-widest text-muted-foreground">{String(projectMaterials.length).padStart(2, '0')} documents</p>
              <h2 id="project-materials-heading" className="mt-2 text-2xl font-extrabold tracking-tight md:text-3xl">Project materials</h2>
            </div>
            <p className="max-w-sm text-sm text-muted-foreground">Project forms, specification, analysis, and review materials shaping the project scope.</p>
          </div>
          <div className="grid gap-4 md:grid-cols-2">
            {projectMaterials.map((document, index) => (
              <DocumentCard key={document.href} document={document} index={index} />
            ))}
          </div>
        </section>

        <section aria-labelledby="presentations-heading" className="flex flex-col gap-7">
          <div className="flex flex-wrap items-end justify-between gap-3 border-b border-border pb-4">
            <div>
              <p className="font-mono text-[10px] uppercase tracking-widest text-muted-foreground">{String(presentations.length).padStart(2, '0')} presentation</p>
              <h2 id="presentations-heading" className="mt-2 text-2xl font-extrabold tracking-tight md:text-3xl">Presentations</h2>
            </div>
            <p className="max-w-sm text-sm text-muted-foreground">Slides used to present and demonstrate the project.</p>
          </div>
          <div className="grid gap-4 md:grid-cols-2">
            {presentations.map((document, index) => (
              <DocumentCard key={document.href} document={document} index={index} />
            ))}
          </div>
        </section>

        <section aria-labelledby="logbooks-heading" className="flex flex-col gap-7">
          <div className="flex flex-wrap items-end justify-between gap-3 border-b border-border pb-4">
            <div>
              <p className="font-mono text-[10px] uppercase tracking-widest text-muted-foreground">{String(logbooks.length).padStart(2, '0')} logbooks</p>
              <h2 id="logbooks-heading" className="mt-2 text-2xl font-extrabold tracking-tight md:text-3xl">Personal logbooks</h2>
            </div>
            <p className="max-w-sm text-sm text-muted-foreground">One logbook per team member, written by that member during CS491.</p>
          </div>
          <div className="grid gap-4 md:grid-cols-2">
            {logbooks.map((document, index) => (
              <DocumentCard key={document.href} document={document} index={index} />
            ))}
          </div>
        </section>
      </div>
    </section>
  )
}
