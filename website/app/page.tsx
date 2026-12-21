import { Contact } from '@/components/site/contact'
import { Goals } from '@/components/site/goals'
import { Hero } from '@/components/site/hero'
import { HowItWorks } from '@/components/site/how-it-works'
import { Navbar } from '@/components/site/navbar'
import { ProjectOverview } from '@/components/site/project-overview'
import { RoadDivider } from '@/components/site/road-divider'
import { Team } from '@/components/site/team'
import { TechStack } from '@/components/site/tech-stack'

export default function Home() {
  return (
    <>
      <Navbar />
      <main>
        <Hero />
        <RoadDivider />
        <ProjectOverview />
        <Goals />
        <HowItWorks />
        <TechStack />
        <Team />
        <RoadDivider />
      </main>
      <Contact />
    </>
  )
}
