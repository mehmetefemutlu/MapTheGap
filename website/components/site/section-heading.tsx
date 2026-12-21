import { Reveal } from './reveal'
import { cn } from '@/lib/utils'

type SectionHeadingProps = {
  eyebrow: string
  title: string
  description?: string
  inverted?: boolean
  as?: 'h1' | 'h2'
}

export function SectionHeading({ eyebrow, title, description, inverted, as = 'h2' }: SectionHeadingProps) {
  const Heading = as

  return (
    <Reveal className="flex max-w-2xl flex-col gap-4">
      <p
        className={cn(
          'font-mono text-xs uppercase tracking-widest',
          inverted ? 'text-primary' : 'text-muted-foreground',
        )}
      >
        {eyebrow}
      </p>
      <Heading className="text-4xl font-extrabold leading-tight tracking-tight text-balance md:text-5xl">
        {title}
      </Heading>
      {description && (
        <p
          className={cn(
            'text-lg leading-relaxed text-pretty',
            inverted ? 'text-asphalt-foreground/70' : 'text-muted-foreground',
          )}
        >
          {description}
        </p>
      )}
    </Reveal>
  )
}
