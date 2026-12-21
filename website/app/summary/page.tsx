import type { Metadata } from 'next'
import { Contact } from '@/components/site/contact'
import { Navbar } from '@/components/site/navbar'
import { ProjectSummary } from '@/components/site/project-summary'

export const metadata: Metadata = {
  title: 'Project Summary | MapTheGap',
  description:
    'Summary of the MapTheGap project: problem definition, proposed solution, intended users, current prototype status, and next steps.',
}

export default function SummaryPage() {
  return (
    <>
      <Navbar />
      <main>
        <ProjectSummary />
      </main>
      <Contact />
    </>
  )
}
