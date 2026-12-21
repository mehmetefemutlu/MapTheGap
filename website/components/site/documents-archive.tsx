import { Download, ExternalLink, FileText } from 'lucide-react'
import { projectDocuments, type DocumentGroup, type ProjectDocument } from '@/lib/site-data'
import { Reveal } from './reveal'
import { SectionHeading } from './section-heading'

const archiveSections: { group: DocumentGroup; title: string; id: string; unit: string; note: string }[] = [
  {
    group: 'Meeting minutes',
    title: 'Meeting minutes',
    id: 'meeting-minutes-heading',
    unit: 'records',
    note: 'Full meeting names and dates are listed for quick reference.',
  },
  {
    group: 'Project documents',
    title: 'Project materials',
    id: 'project-materials-heading',
    unit: 'documents',
    note: 'Forms, specification, analysis, and review materials shaping the project scope.',
  },
  {
    group: 'Presentations',
    title: 'Presentations',
    id: 'presentations-heading',
    unit: 'presentations',
    note: 'Slides from the pitch, progress meetings, and demo. Most are also available in Turkish.',
  },
]

function DocumentCard({ document, index }: { document: ProjectDocument; index: number }) {
  const isPdf = document.format === 'PDF'

  return (
    <Reveal delay={index * 80} className="flex h-full flex-col rounded-lg border border-border bg-card p-6 transition-colors hover:border-foreground/50 md:p-7">
      <div className="flex items-start justify-between gap-4">
        <span className="inline-flex items-center gap-2 rounded-sm bg-primary/45 px-2.5 py-1 font-mono text-[10px] uppercase tracking-wide text-foreground">
          <FileText className="size-3.5" aria-hidden="true" />
          {document.category}
        </span>
        <span className="shrink-0 font-mono text-[10px] uppercase tracking-wider text-muted-foreground">
          {document.format}
          {document.translation ? ' · EN / TR' : ''}
        </span>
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
        {document.translation ? (
          <a
            href={document.translation.href}
            target="_blank"
            rel="noopener noreferrer"
            lang="tr"
            className="inline-flex min-h-10 items-center gap-2 rounded-md border border-foreground/30 px-4 text-sm font-semibold transition-colors hover:bg-primary"
          >
            {document.translation.language} version <ExternalLink className="size-3.5" aria-hidden="true" />
          </a>
        ) : null}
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
          description="Meeting records, project reports, presentations, and supporting materials in one place. As the project grows, this archive can expand without crowding the homepage."
        />

        {archiveSections.map((section) => {
          const documents = projectDocuments.filter((document) => document.group === section.group)

          return (
            <section key={section.group} aria-labelledby={section.id} className="flex flex-col gap-7">
              <div className="flex flex-wrap items-end justify-between gap-3 border-b border-border pb-4">
                <div>
                  <p className="font-mono text-[10px] uppercase tracking-widest text-muted-foreground">
                    {String(documents.length).padStart(2, '0')} {section.unit}
                  </p>
                  <h2 id={section.id} className="mt-2 text-2xl font-extrabold tracking-tight md:text-3xl">
                    {section.title}
                  </h2>
                </div>
                <p className="max-w-sm text-sm text-muted-foreground">{section.note}</p>
              </div>
              <div className="grid gap-4 md:grid-cols-2">
                {documents.map((document, index) => (
                  <DocumentCard key={document.href} document={document} index={index} />
                ))}
              </div>
            </section>
          )
        })}
      </div>
    </section>
  )
}
