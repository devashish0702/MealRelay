import { Link } from 'react-router-dom';
import { ArrowLeft, Layers } from 'lucide-react';
import { AppShell } from '../components/layout';
import { Button, EmptyState } from '../components/ui';

export function WorkspaceSectionPage({ title, endpointHint }) {
  return (
    <AppShell title={title} subtitle="Module route wired to the shared MealRelay AppShell">
      <EmptyState
        icon={<Layers className="h-6 w-6" />}
        title={`${title} module view pending`}
        description={`Project setup, layout shell, and design system are verified. This view will connect to ${endpointHint} in the next phase without fake records.`}
        action={
          <Link to="/dashboard">
            <Button variant="obsidian" size="md" iconLeft={<ArrowLeft className="h-4 w-4" />}>
              Back to Overview
            </Button>
          </Link>
        }
      />
    </AppShell>
  );
}
