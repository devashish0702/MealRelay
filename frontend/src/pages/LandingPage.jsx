import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowDown,
  ArrowRight,
  Check,
  Clock3,
  HandHeart,
  Leaf,
  MapPin,
  ShieldCheck,
  Truck,
  Utensils,
} from 'lucide-react';
import { authApi } from '../api/authApi';
import { PublicLayout } from '../components/layout';

const ROLES = [
  {
    id: 'PROVIDER',
    label: 'Provider',
    icon: Utensils,
    title: 'Share surplus while it is still fresh.',
    description:
      'Publish what is available, set a safe pickup window, and follow each claim through collection.',
    cta: 'Join as a provider',
    to: '/register/provider',
    details: ['Create a donation with expiry details', 'Review and approve claims', 'Confirm the pickup handoff'],
  },
  {
    id: 'NGO',
    label: 'NGO',
    icon: HandHeart,
    title: 'Find food that fits your community.',
    description:
      'Discover current donations, claim the quantity you can use, and confirm the delivery when it arrives.',
    cta: 'Join as an NGO',
    to: '/register/ngo',
    details: ['Browse available nearby food', 'Claim a full or partial quantity', 'Verify safe receipt'],
  },
  {
    id: 'VOLUNTEER',
    label: 'Volunteer',
    icon: Truck,
    title: 'Turn a nearby trip into a rescue.',
    description:
      'Choose an open delivery, verify pickup with the provider, and keep the handoff clear for everyone.',
    cta: 'Join as a volunteer',
    to: '/register/volunteer',
    details: ['Set your availability', 'Accept a delivery task', 'Confirm pickup and arrival'],
  },
];

const WORKFLOW = [
  {
    label: 'Share',
    icon: Utensils,
    title: 'A provider lists safe surplus.',
    description:
      'The provider records the available quantity, pickup window, and expiry so organizations can make an informed decision.',
    note: 'Provider workspace',
  },
  {
    label: 'Claim',
    icon: HandHeart,
    title: 'An NGO claims what it can use.',
    description:
      'Verified NGOs discover available donations and request a full or partial quantity. The backend protects stock when claims arrive together.',
    note: 'NGO discovery',
  },
  {
    label: 'Deliver',
    icon: Truck,
    title: 'A volunteer completes the handoff.',
    description:
      'A volunteer verifies pickup with the provider’s OTP. After arrival, the NGO verifies receipt with its separate delivery OTP.',
    note: 'Two-step handoff',
  },
];

export function LandingPage() {
  const [apiHealth, setApiHealth] = useState({ status: 'checking', label: 'Checking service status' });
  const [activeRole, setActiveRole] = useState(ROLES[0]);
  const [activeStep, setActiveStep] = useState(0);

  useEffect(() => {
    let active = true;
    authApi
      .health()
      .then((res) => {
        if (active && res?.status === 'UP') {
          setApiHealth({ status: 'up', label: 'Live API Connected' });
        } else if (active) {
          setApiHealth({ status: 'offline', label: 'API is not available right now' });
        }
      })
      .catch(() => {
        if (active) {
          setApiHealth({ status: 'offline', label: 'API is not available right now' });
        }
      });
    return () => {
      active = false;
    };
  }, []);

  const ActiveRoleIcon = activeRole.icon;
  const activeWorkflow = WORKFLOW[activeStep];
  const ActiveWorkflowIcon = activeWorkflow.icon;

  return (
    <PublicLayout>
      <section className="landing-hero relative overflow-hidden px-5 py-12 sm:px-10 sm:py-16 lg:px-14 lg:py-20">
        <div className="landing-orb landing-orb-one" aria-hidden="true" />
        <div className="landing-orb landing-orb-two" aria-hidden="true" />
        <div className="relative mx-auto grid max-w-6xl items-center gap-12 lg:grid-cols-[1.05fr_.95fr] lg:gap-16">
          <div className="max-w-2xl">
            <div className="mb-6 inline-flex items-center gap-2 rounded-full border border-line bg-surface/80 px-3 py-1.5 text-xs font-semibold text-ink-secondary shadow-card">
              <Leaf className="h-3.5 w-3.5 text-limebrand-deep" aria-hidden="true" />
              A clearer route from surplus to shelter
            </div>

            

            <h1 className="max-w-2xl text-4xl font-bold leading-[1.05] tracking-[-0.045em] text-ink sm:text-5xl lg:text-[4.25rem]">
              Coordinate food rescue,
              <span className="landing-heading-accent"> deliver with certainty.</span>
            </h1>
            <p className="mt-6 max-w-xl text-base leading-7 text-ink-secondary sm:text-lg">
              Bring verified food providers, community organizations, and local volunteers into one
              careful, trackable rescue flow.
            </p>

            <div className="mt-8 flex flex-wrap items-center gap-3">
              <Link
                to="/register"
                className="landing-primary-link inline-flex items-center gap-2 rounded-full px-5 py-3 text-sm font-bold"
              >
                Start a rescue
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </Link>
              <a
                href="#how-it-works"
                className="inline-flex items-center gap-2 rounded-full border border-line-strong bg-surface/75 px-5 py-3 text-sm font-semibold text-ink transition hover:-translate-y-0.5 hover:border-limebrand-deep"
              >
                Explore the journey
                <ArrowDown className="h-4 w-4" aria-hidden="true" />
              </a>
            </div>

            <div className="mt-9 flex flex-wrap gap-x-6 gap-y-3 text-xs font-medium text-ink-secondary">
              <span className="inline-flex items-center gap-2">
                <ShieldCheck className="h-4 w-4 text-limebrand-deep" aria-hidden="true" />
                Verified participants
              </span>
              <span className="inline-flex items-center gap-2">
                <Clock3 className="h-4 w-4 text-limebrand-deep" aria-hidden="true" />
                Expiry-aware listings
              </span>
              <span className="inline-flex items-center gap-2">
                <MapPin className="h-4 w-4 text-limebrand-deep" aria-hidden="true" />
                Clear pickup details
              </span>
            </div>
          </div>

          <div className="landing-preview-card relative mx-auto w-full max-w-[500px]">
            <div className="landing-preview-topline">
              <span className="landing-preview-kicker">MEET YOUR MEALRELAY ROLE</span>
              <span className="landing-preview-mark" aria-hidden="true">
                <span />
                <span />
                <span />
                <span />
              </span>
            </div>

            <div className="landing-role-switch" role="group" aria-label="Choose a role to preview">
              {ROLES.map((role) => (
                <button
                  key={role.id}
                  type="button"
                  aria-pressed={activeRole.id === role.id}
                  onClick={() => setActiveRole(role)}
                  className={`landing-role-option ${activeRole.id === role.id ? 'is-selected' : ''}`}
                >
                  {role.label}
                </button>
              ))}
            </div>

            <div className="landing-role-preview" aria-live="polite">
              <div className="landing-role-icon">
                <ActiveRoleIcon className="h-6 w-6" aria-hidden="true" />
              </div>
              <p className="mt-5 text-xs font-bold uppercase tracking-[0.16em] text-limebrand-deep">
                {activeRole.label} workspace
              </p>
              <h2 className="mt-2 text-2xl font-bold leading-tight tracking-tight text-ink sm:text-[1.8rem]">
                {activeRole.title}
              </h2>
              <p className="mt-3 text-sm leading-6 text-ink-secondary">{activeRole.description}</p>

              <ul className="mt-5 space-y-2.5">
                {activeRole.details.map((detail) => (
                  <li key={detail} className="flex items-start gap-2.5 text-sm font-medium text-ink">
                    <span className="mt-0.5 inline-flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-limebrand-soft text-limebrand-deep">
                      <Check className="h-3 w-3" aria-hidden="true" />
                    </span>
                    {detail}
                  </li>
                ))}
              </ul>

              <Link
                to={activeRole.to}
                className="mt-7 inline-flex items-center gap-2 text-sm font-bold text-ink transition hover:gap-3"
              >
                {activeRole.cta}
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </Link>
            </div>

            <div className="landing-route-visual" aria-hidden="true">
              <div className="landing-route-node">
                <Utensils className="h-4 w-4" />
              </div>
              <span className="landing-route-line" />
              <div className="landing-route-node landing-route-node-highlight">
                <HandHeart className="h-4 w-4" />
              </div>
              <span className="landing-route-line" />
              <div className="landing-route-node">
                <Truck className="h-4 w-4" />
              </div>
              <span className="landing-route-label">A shared rescue journey</span>
            </div>
          </div>
        </div>
      </section>

      <section id="how-it-works" className="landing-workflow px-5 py-16 sm:px-10 sm:py-20 lg:px-14">
        <div className="mx-auto max-w-6xl">
          <div className="grid gap-8 lg:grid-cols-[.8fr_1.2fr] lg:items-end">
            <div>
              <p className="landing-section-eyebrow">HOW A RESCUE MOVES</p>
              <h2 className="mt-3 max-w-lg text-3xl font-bold leading-tight tracking-[-0.035em] text-ink sm:text-4xl">
                Small steps.
                <span className="block text-limebrand-deep">A meaningful handoff.</span>
              </h2>
            </div>
            <p className="max-w-xl text-sm leading-6 text-ink-secondary lg:justify-self-end">
              Follow the real MealRelay flow. Pick a step to see how providers, NGOs, and volunteers
              work together—without losing sight of food safety or accountability.
            </p>
          </div>

          <div className="landing-stepper mt-9" role="tablist" aria-label="MealRelay rescue steps">
            {WORKFLOW.map((step, index) => {
              const StepIcon = step.icon;
              const selected = activeStep === index;
              return (
                <button
                  key={step.label}
                  type="button"
                  role="tab"
                  id={`rescue-step-tab-${index}`}
                  aria-selected={selected}
                  aria-controls="rescue-step-panel"
                  onClick={() => setActiveStep(index)}
                  className={`landing-step-tab ${selected ? 'is-active' : ''}`}
                >
                  <span className="landing-step-number">0{index + 1}</span>
                  <span className="landing-step-icon">
                    <StepIcon className="h-4 w-4" aria-hidden="true" />
                  </span>
                  <span className="landing-step-label">{step.label}</span>
                </button>
              );
            })}
          </div>

          <div
            id="rescue-step-panel"
            role="tabpanel"
            aria-labelledby={`rescue-step-tab-${activeStep}`}
            className="landing-step-panel"
          >
            <div className="landing-step-panel-icon">
              <ActiveWorkflowIcon className="h-7 w-7" aria-hidden="true" />
            </div>
            <div className="min-w-0 flex-1">
              <span className="inline-flex rounded-full bg-limebrand-soft px-3 py-1 text-[11px] font-bold uppercase tracking-[0.12em] text-limebrand-deep">
                {activeWorkflow.note}
              </span>
              <h3 className="mt-3 text-xl font-bold tracking-tight text-ink sm:text-2xl">
                {activeWorkflow.title}
              </h3>
              <p className="mt-2 max-w-2xl text-sm leading-6 text-ink-secondary">
                {activeWorkflow.description}
              </p>
            </div>
            <span className="landing-step-panel-count">0{activeStep + 1}<span> / 03</span></span>
          </div>
        </div>
      </section>

      <section id="roles" className="landing-roles px-5 py-16 sm:px-10 sm:py-20 lg:px-14">
        <div className="mx-auto max-w-6xl">
          <div className="mb-8 flex flex-wrap items-end justify-between gap-4">
            <div>
              <p className="landing-section-eyebrow">FIND YOUR PLACE IN THE FLOW</p>
              <h2 className="mt-3 text-2xl font-bold tracking-tight text-ink sm:text-3xl">
                One shared goal. Three ways to help.
              </h2>
              <p className="mt-2 text-sm text-ink-secondary">
                All participants complete admin verification before joining live food rescue.
              </p>
            </div>
            <Link to="/about" className="inline-flex items-center gap-2 text-sm font-bold text-ink hover:text-limebrand-deep">
              Learn about MealRelay <ArrowRight className="h-4 w-4" aria-hidden="true" />
            </Link>
          </div>

          <div className="grid gap-4 md:grid-cols-3">
            {ROLES.map((role, index) => {
              const RoleIcon = role.icon;
              return (
                <article key={role.id} className={`landing-role-card landing-role-card-${index + 1}`}>
                  <div className="flex items-start justify-between gap-4">
                    <span className="landing-role-card-icon">
                      <RoleIcon className="h-5 w-5" aria-hidden="true" />
                    </span>
                    <span className="text-xs font-bold tracking-[0.15em] text-ink-muted">0{index + 1}</span>
                  </div>
                  <h3 className="mt-6 text-xl font-bold text-ink">{role.label}s</h3>
                  <p className="mt-2 min-h-[4.5rem] text-sm leading-6 text-ink-secondary">{role.description}</p>
                  <Link to={role.to} className="landing-role-card-link">
                    Register as {role.label}
                    <ArrowRight className="h-4 w-4" aria-hidden="true" />
                  </Link>
                </article>
              );
            })}
          </div>

          <div className="landing-governance-note mt-5">
            <div className="landing-governance-icon">
              <ShieldCheck className="h-5 w-5" aria-hidden="true" />
            </div>
            <div className="min-w-0 flex-1">
              <h3 className="text-sm font-bold text-ink">Trust is part of the workflow.</h3>
              <p className="mt-1 text-sm leading-5 text-ink-secondary">
                Providers, NGOs, and volunteers are verified before live rescue actions. Admin access
                is provisioned privately.
              </p>
            </div>
            <Link to="/login" className="landing-governance-link">
              Sign in <ArrowRight className="h-4 w-4" aria-hidden="true" />
            </Link>
          </div>
        </div>
      </section>
    </PublicLayout>
  );
}
