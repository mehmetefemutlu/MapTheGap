import type { Metadata } from 'next'
import { Contact } from '@/components/site/contact'
import { DocumentsArchive } from '@/components/site/documents-archive'
import { Navbar } from '@/components/site/navbar'

export const metadata: Metadata = {
  title: 'Project Documents | MapTheGap',
  description: 'Browse MapTheGap meeting minutes, project information form, project specification, analysis and requirements report, innovation assessment, demo presentation, and personal logbooks.',
}

export default function DocumentsPage() {
  return (
    <>
      <Navbar />
      <main>
        <DocumentsArchive />
      </main>
      <Contact />
    </>
  )
}
