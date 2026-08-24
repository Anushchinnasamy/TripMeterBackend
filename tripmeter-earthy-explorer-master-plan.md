# TripMeter --- Earthy Explorer Awwwards Frontend Master Plan

## Master instruction for Claude Code

Build a complete, production-quality frontend for the existing
**TripMeter Backend** repository.

The backend is the source of truth. Audit the repository before
implementing the frontend, preserve every API contract and business
rule, and do not invent data or calculations that the backend already
owns.

The approved visual direction is:

# EARTHY EXPLORER

Think:

**premium mobility + travel editorial + rider lifestyle + financial
intelligence**

Reference feeling:

**Patagonia / premium automotive editorial / Apple-level product polish
/ modern fintech intelligence**

This is intentionally different from Spicyeat and the ticket-booking
project.

------------------------------------------------------------------------

# 1. Backend-first audit

Before coding, inspect the complete backend and produce a concise
implementation report.

The repository is a Spring Boot modular monolith using
package-by-feature.

Verify the actual implementation of:

-   authentication
-   rider profile
-   emergency contacts
-   vehicles
-   shifts
-   fuel entries
-   EV charging
-   mileage
-   earnings
-   expenses
-   recurring expenses
-   fixed-cost allocation
-   maintenance rate
-   loans
-   EMI schedules
-   prepayment simulation
-   monthly ledger
-   monthly growth
-   benchmarks
-   platforms
-   documents
-   document expiry
-   data export
-   synchronization
-   jobs/outbox

The currently known API groups are:

``` text
/api/v1/auth
/api/v1/benchmarks
/api/v1/documents
/api/v1/files
/api/v1/earnings
/api/v1/vehicles
/api/v1/vehicles/{vehicleId}/ev-projection
/api/v1/vehicles/{vehicleId}/maintenance-rate
/api/v1/vehicles/{vehicleId}/mileage
/api/v1/expenses
/api/v1/recurring-expenses
/api/v1/fuel-entries
/api/v1/charge-entries
/api/v1/fuel-price
/api/v1/loans
/api/v1/monthly
/api/v1/platforms
/api/v1/me
/api/v1/shifts
/api/v1/sync
/api/v1/me/export
```

Verify all endpoints and DTOs from source code before implementation.

Do not guess response fields.

------------------------------------------------------------------------

# 2. Product positioning

TripMeter should not feel like a basic expense tracker.

The backend calculates meaningful rider intelligence including:

-   gross earnings
-   tips
-   variable costs
-   fixed costs
-   net earnings
-   cost per kilometre
-   maintenance cost rate
-   mileage
-   monthly growth
-   gross-vs-net divergence
-   EV break-even
-   EMI schedules
-   prepayment savings
-   city/platform benchmarks
-   document expiry
-   service due

The frontend should make this intelligence the product's core value.

Position it as:

> **Your ride. Your vehicle. Your money.**

TripMeter becomes a personal operating system for gig riders.

------------------------------------------------------------------------

# 3. Approved visual identity --- Earthy Explorer

## Core palette

Use a dark, warm, natural palette.

``` text
Obsidian Forest     #0C100D
Deep Olive          #182018
Moss                #4F6B3A
Sage                #8FA17A
Warm Amber          #D98A2B
Burnished Gold      #E3A548
Sand                #E8DDC7
Warm Ivory          #F6F1E7
Muted Stone         #A9A293
Border              rgba(255,255,255,.10)
```

The exact tokens may be adjusted after implementation, but the identity
should remain:

**forest + olive + amber + sand + warm ivory**

Avoid neon green.

Avoid generic banking blue.

Avoid excessive gradients.

------------------------------------------------------------------------

# 4. Typography

Use an editorial serif for major statements and a clean sans-serif for
the product UI.

Recommended:

``` text
Display:
DM Serif Display
or Cormorant Garamond

UI / Body:
Inter
or DM Sans
```

Use:

-   large editorial headlines
-   strong numeric typography
-   compact metric labels
-   generous whitespace
-   clear financial hierarchy

Example:

``` text
YOUR WORK.
YOUR MACHINE.
YOUR MONEY.
```

Use serif selectively so the interface remains readable.

------------------------------------------------------------------------

# 5. Realistic AI-generated imagery --- approved

**Realistic AI-generated imagery is explicitly allowed and encouraged.**

Use original photorealistic imagery for the brand and selected product
surfaces.

### Vehicle imagery

Generate:

-   realistic scooters
-   motorcycles
-   EV scooters
-   commuter bikes
-   delivery motorcycles

Requirements:

-   physically believable vehicles
-   realistic proportions
-   natural reflections
-   realistic lighting
-   clean backgrounds where used inside cards
-   cinematic editorial shots for hero sections

### Rider imagery

Generate:

-   realistic riders
-   delivery/work scenes
-   helmeted riders
-   riders preparing for shifts
-   riders beside their vehicles
-   realistic urban environments

Avoid identifiable real people.

### Road and travel imagery

Generate:

-   Indian city streets
-   highways
-   monsoon roads
-   sunrise/sunset rides
-   fuel stations
-   charging stations
-   scenic roads
-   urban delivery environments

Keep imagery geographically believable.

### EV imagery

Generate:

-   realistic electric scooters
-   EV charging stations
-   charging cables
-   battery/energy visual metaphors
-   modern urban EV scenes

### Financial/abstract imagery

Do not put AI photography behind every chart.

Use photography primarily for:

-   onboarding
-   dashboard hero
-   vehicle pages
-   EV section
-   profile/empty states
-   marketing/landing surfaces

Charts and financial intelligence should remain clean.

### AI image quality

Prefer:

-   photorealism
-   natural textures
-   cinematic depth of field
-   professional automotive photography
-   realistic shadows
-   coherent color grading
-   subtle film grain where appropriate

Avoid:

-   distorted vehicles
-   impossible road geometry
-   malformed people
-   obvious AI artifacts
-   random text/logos
-   fake company/platform branding
-   unrealistic dashboard numbers embedded in images

Store assets in a centralized structure such as:

``` text
frontend/public/images/ai/
  hero/
  vehicles/
  riders/
  roads/
  ev/
  cities/
  onboarding/
```

Do not hardcode image URLs throughout components.

------------------------------------------------------------------------

# 6. Overall application shell

Create a premium responsive shell.

Desktop sidebar or top navigation may use:

``` text
TRIPMETER

Overview
Shifts
Earnings
Vehicle
Fuel & Charging
Expenses
Loans
Monthly
Benchmarks
Documents
Profile
Settings
```

Use the actual implemented feature set.

Mobile should use:

-   compact top bar
-   bottom navigation for primary areas
-   sheets/drawers for secondary navigation

The shell should feel like a premium mobility application rather than a
generic admin dashboard.

------------------------------------------------------------------------

# 7. Dashboard --- flagship page

This should be the primary experience.

Hero:

``` text
GOOD EVENING.

Your work.
Your machine.
Your money.

Today
```

Then the headline metric:

``` text
NET EARNINGS

₹2,840

↑ 12.4% vs yesterday
```

Use actual `/api/v1/earnings/dashboard` data.

Do not fabricate values.

------------------------------------------------------------------------

## Dashboard sections

Potential structure:

``` text
Greeting / date
↓
Net earnings hero
↓
Gross vs net
↓
Today metrics
↓
Earnings chart
↓
Vehicle snapshot
↓
Fuel/mileage snapshot
↓
Monthly financial intelligence
↓
Upcoming service/document reminders
↓
Quick actions
```

Only show sections supported by actual APIs.

------------------------------------------------------------------------

# 8. Dashboard visual style

Use an editorial split:

``` text
LEFT
large financial metric
copy
quick actions

RIGHT
realistic AI vehicle/rider image
```

Under it:

``` text
Earnings
Distance
Hours
Trips
Mileage
```

Use large numbers.

Use subtle amber highlights.

------------------------------------------------------------------------

# 9. Dashboard animation

Initial load:

``` text
background
↓
navigation
↓
headline
↓
net earnings
↓
supporting metrics
↓
vehicle image
↓
charts
```

Use GSAP/Framer Motion.

Charts should draw/reveal rather than simply appear.

Numbers can count up only when this improves comprehension.

Do not over-animate financial data.

------------------------------------------------------------------------

# 10. Earnings

Create a dedicated earnings intelligence page.

Use:

``` text
Net earnings
Gross earnings
Tips
Variable costs
Fixed costs
Distance
Hours
```

Use actual `/api/v1/earnings/daily`, `/range`, and `/dashboard`.

------------------------------------------------------------------------

## Earnings visualization

Create:

-   daily earnings chart
-   gross vs net comparison
-   cost trend
-   earnings per hour
-   earnings per kilometre where supported

Highlight divergence:

``` text
GROSS ↑ 8%

NET ↑ 2%

Costs are absorbing most of the growth.
```

Only show this insight when supported by actual calculations/data.

------------------------------------------------------------------------

# 11. Shifts

Create a rider-focused shift experience.

Show:

-   shift date
-   start/end
-   duration
-   platform
-   gross earnings
-   distance
-   status

Use actual shift APIs.

### Shift creation

Make the form fast and mobile-friendly.

The rider should be able to enter a shift in seconds.

Use:

-   large touch targets
-   numeric input
-   date/time controls
-   platform selector

------------------------------------------------------------------------

# 12. Shift visualization

A day can feel like a timeline:

``` text
06:30 ───────── 10:45
Morning shift

12:00 ───────── 16:30
Afternoon shift

18:00 ───────── 22:15
Evening shift
```

Use actual data.

Animate timeline entry subtly.

------------------------------------------------------------------------

# 13. Vehicle Intelligence

This is the second flagship page.

Visual:

``` text
MY VEHICLE

HONDA ACTIVA 6G

12,842 km
TOTAL ODOMETER

48.3 km/l
CURRENT MILEAGE

SERVICE DUE
1,240 km
```

Use a large realistic AI-generated vehicle image if a real vehicle image
is not available.

------------------------------------------------------------------------

# 14. Vehicle card

The vehicle should feel like a physical object.

Use:

-   large image
-   odometer
-   mileage
-   service status
-   fuel/EV state
-   active/archive state

Hover:

-   subtle image movement
-   gentle parallax
-   detail reveal

Do not make the card look like an ecommerce product.

------------------------------------------------------------------------

# 15. Vehicle detail

Include actual functionality:

-   view vehicle
-   create vehicle
-   update vehicle
-   activate
-   archive
-   mileage
-   maintenance rate
-   EV projection where applicable

Use actual APIs.

------------------------------------------------------------------------

# 16. Fuel

Create a premium fuel tracking experience.

Show:

``` text
CURRENT MILEAGE

48.3 km/l

FUEL COST THIS MONTH

₹4,820

COST / KM

₹2.10
```

Use actual fuel entries and mileage calculations.

Explain insufficient data honestly when backend returns it.

Never fabricate mileage.

------------------------------------------------------------------------

# 17. Fuel entry

Make data entry extremely fast.

Fields based on actual request DTO:

-   odometer
-   litres
-   price
-   full/partial tank
-   date
-   station/source if supported

Use actual validation.

------------------------------------------------------------------------

# 18. Mileage intelligence

Visualize actual rolling mileage.

Show:

-   valid intervals
-   current mileage
-   weighted rolling mileage
-   insufficient-data state
-   distance-weighted trend

Avoid presenting an estimate as a precise measurement.

If backend says:

`INSUFFICIENT_DATA`

show that explicitly.

------------------------------------------------------------------------

# 19. EV / charging

Create a dedicated EV experience.

Use realistic AI-generated EV scooter imagery.

Show:

-   charging entries
-   battery data
-   grid units where available
-   charging cost
-   EV efficiency
-   projected savings
-   break-even

------------------------------------------------------------------------

# 20. EV projection

Make the calculation visually understandable.

Example:

``` text
CURRENT VEHICLE

₹2.10 / km

CANDIDATE EV

₹0.72 / km

────────────────

ESTIMATED SAVINGS

₹1.38 / km

────────────────

BREAK-EVEN

28,400 km
18 months
```

Use actual `/vehicles/{vehicleId}/ev-projection`.

Do not recalculate the backend algorithm in the frontend.

------------------------------------------------------------------------

# 21. Expenses

Create a financial management experience.

Categories based on backend:

-   fuel/charge-related where appropriate
-   maintenance
-   insurance
-   connectivity
-   EMI
-   other supported categories

Show:

``` text
THIS MONTH

₹16,320

Fuel          38%
EMI           18%
Maintenance   12%
Fixed         10%
Other         22%
```

Use actual expense data.

------------------------------------------------------------------------

# 22. Recurring expenses

Create a simple management UI:

``` text
Insurance
₹8,400 / year

Phone plan
₹399 / month

Loan EMI
₹2,450 / month
```

Allow:

-   create
-   list
-   deactivate

Use actual recurring-expense APIs.

------------------------------------------------------------------------

# 23. Fixed-cost allocation

This is an important backend intelligence feature.

Explain it simply:

> Your monthly fixed costs are allocated across the days you actually
> worked.

Show:

``` text
MONTHLY FIXED COST

₹12,480

WORKING DAYS

18

COST / WORKING DAY

₹693
```

Use actual `/expenses/fixed-cost-allocation`.

------------------------------------------------------------------------

# 24. Maintenance intelligence

Show:

``` text
MAINTENANCE RATE

₹0.42 / km

Based on:
2,840 km logged
₹1,193 maintenance

STATUS
Calculated
```

If backend returns an estimated/default value, clearly label:

`Estimated`

Do not hide uncertainty.

------------------------------------------------------------------------

# 25. Loans

Create a premium financial page.

Show:

``` text
ACTIVE LOANS

Vehicle Loan

Outstanding
₹1,42,800

EMI
₹4,820

Next payment
12 Aug
```

Use actual loan APIs.

------------------------------------------------------------------------

# 26. EMI schedule

Create a clear schedule:

``` text
#01
₹4,820
Interest ₹...
Principal ₹...

#02
₹4,820
...
```

Use expandable rows.

------------------------------------------------------------------------

# 27. Prepayment simulator

This should be a standout interaction.

Inputs:

``` text
PREPAYMENT

₹20,000
```

Output:

``` text
CURRENT TENURE
29 months

NEW TENURE
24 months

INTEREST SAVED
₹8,420
```

Animate the numbers when the amount changes.

Use the actual `/simulate-prepayment` API.

Do not reproduce the amortization formula independently if the backend
already provides the authoritative result.

------------------------------------------------------------------------

# 28. Monthly financial intelligence

Create a premium monthly page.

Hero:

``` text
MAY 2026

₹42,840
NET EARNINGS

↑ 8.4%
```

Use monthly APIs:

-   manual
-   derived
-   growth

Show:

-   gross
-   net
-   costs
-   distance
-   hours
-   growth

------------------------------------------------------------------------

# 29. Gross-vs-net divergence

Make this one of TripMeter's signature insights.

Example:

``` text
GROSS
₹58,400
↑ 8%

NET
₹42,840
↑ 2%

COSTS ARE EATING
YOUR GROWTH
```

Use an editorial insight card.

Only display conclusions supported by real values.

------------------------------------------------------------------------

# 30. Growth visualization

Show monthly history:

``` text
JAN  ₹34,200
FEB  ₹38,100
MAR  ₹40,500
APR  ₹39,600
MAY  ₹42,840
```

Use a clean chart.

Do not show misleading percentages when backend returns:

-   `NO_BASELINE`
-   `NEGATIVE_BASELINE`

Instead explain why growth is unavailable.

------------------------------------------------------------------------

# 31. Benchmarks

This can become a strong intelligence page.

Show:

``` text
YOUR NET / HOUR

₹285

CITY MEDIAN

₹248

YOUR POSITION

ABOVE MEDIAN
```

If backend provides percentile data, show it.

Respect benchmark k-anonymity.

If cohort is insufficient:

``` text
NOT ENOUGH COHORT DATA

More riders are required before a benchmark can be published.
```

Never expose restricted cohort data.

------------------------------------------------------------------------

# 32. Platforms

Show supported platforms.

Use actual platform data.

Create platform comparison where backend supports meaningful comparison:

``` text
Platform A
₹...
/ hour

Platform B
₹...
/ hour
```

Do not infer unsupported conclusions.

------------------------------------------------------------------------

# 33. Documents

Create a document vault.

Visual:

``` text
DOCUMENTS

Driving Licence
Valid until 14 Sep

Insurance
Expires in 32 days

RC
Valid
```

Use status:

-   valid
-   expiring
-   expired

------------------------------------------------------------------------

# 34. Expiry reminders

Use visual urgency:

``` text
32 DAYS
SAFE

15 DAYS
RENEW SOON

7 DAYS
ACTION NEEDED

EXPIRED
RENEW NOW
```

The backend handles reminder windows.

The frontend should surface the state, not duplicate reminder
scheduling.

------------------------------------------------------------------------

# 35. Profile

Create a warm rider profile.

Use:

-   name
-   phone
-   emergency contacts
-   profile details
-   account security
-   logout
-   delete account

Sensitive fields should remain protected.

------------------------------------------------------------------------

# 36. Emergency contacts

Create a clear contact management interface.

Support:

-   list
-   add
-   edit
-   make primary
-   delete

Use actual APIs.

------------------------------------------------------------------------

# 37. Authentication

Create:

-   login
-   registration
-   password verification
-   refresh-token flow
-   step-up authentication if exposed to the UI

Use an Earthy Explorer hero image:

realistic rider + motorcycle + early morning city road.

Do not change authentication behavior.

------------------------------------------------------------------------

# 38. Data export

Create a simple but premium export center.

Example:

``` text
YOUR DATA

Download a complete copy of your TripMeter data.

[ Export Data ]
```

Show export status.

Use the actual `/api/v1/me/export`.

------------------------------------------------------------------------

# 39. Offline sync

If the frontend exposes sync functionality:

Create a clear sync status:

``` text
SYNCED
Last synced 2 min ago
```

and:

``` text
12 entries waiting to sync
[ Sync now ]
```

Use actual `/api/v1/sync/batch`.

Do not fake synchronization state.

------------------------------------------------------------------------

# 40. Jobs/admin

If jobs are exposed only for internal operations, do not surface them in
the rider UI.

If an admin UI exists, create a separate operations interface.

------------------------------------------------------------------------

# 41. AI image placement strategy

Use imagery intentionally.

### High-image surfaces

-   onboarding
-   dashboard hero
-   vehicle detail
-   EV
-   authentication
-   empty states
-   marketing/about
-   document/vehicle reminders where tasteful

### Low-image surfaces

-   earnings charts
-   expenses
-   loans
-   EMI schedules
-   benchmarks
-   data tables

This keeps the application premium rather than visually noisy.

------------------------------------------------------------------------

# 42. Motion architecture

Use:

### Framer Motion

For:

-   cards
-   forms
-   modals
-   drawers
-   list transitions
-   number state changes
-   small UI feedback

### GSAP + ScrollTrigger

For:

-   landing/dashboard hero
-   editorial sections
-   vehicle image choreography
-   chart reveals
-   scroll-linked storytelling

### Lenis

For smooth desktop scrolling where appropriate.

Do not use heavy scroll effects inside dense data-entry screens.

------------------------------------------------------------------------

# 43. Signature Earthy Explorer interaction

Create a subtle visual language around movement.

For example:

-   route-line motifs
-   road-like separators
-   map-inspired dotted patterns
-   elevation/contour-line backgrounds
-   subtle amber markers
-   directional arrows
-   odometer-inspired numbers

Use these as accents, not as decoration everywhere.

------------------------------------------------------------------------

# 44. Dashboard vehicle parallax

Desktop only:

The AI-generated vehicle image can subtly move with pointer position.

Keep it restrained.

On mobile:

Disable pointer parallax.

------------------------------------------------------------------------

# 45. Chart animations

When charts enter:

-   draw line
-   reveal bars
-   animate donut
-   count numbers

Do not animate continuously.

The data should remain readable.

------------------------------------------------------------------------

# 46. Mobile design

TripMeter is likely to be used while moving/working, so mobile usability
is critical.

Prioritize:

-   quick shift entry
-   quick expense entry
-   quick fuel entry
-   quick earnings overview
-   vehicle status
-   service alerts

Use a bottom navigation such as:

``` text
Home
Activity
Vehicle
Money
More
```

Map actual routes into these groups.

------------------------------------------------------------------------

# 47. Accessibility

Preserve:

-   semantic HTML
-   keyboard navigation
-   focus states
-   ARIA labels
-   contrast
-   readable numbers
-   accessible forms
-   reduced motion

Respect:

`prefers-reduced-motion`

------------------------------------------------------------------------

# 48. Performance

Optimize:

-   AI images
-   image formats
-   lazy loading
-   charts
-   rendering
-   API requests
-   animations

Do not ship unnecessarily large WebGL/3D content.

TripMeter does not need Three.js.

------------------------------------------------------------------------

# 49. Data integrity

Absolute rule:

``` text
Backend owns calculations.
Frontend owns presentation.
```

Do not duplicate:

-   mileage calculations
-   earnings calculations
-   fixed-cost allocation
-   EMI math
-   EV break-even
-   benchmark calculations
-   monthly growth

The frontend displays authoritative backend responses.

------------------------------------------------------------------------

# 50. Loading/error/empty states

Create polished states for:

-   dashboard
-   earnings
-   shifts
-   vehicles
-   fuel
-   charging
-   expenses
-   loans
-   monthly
-   benchmarks
-   documents
-   profile

Never show fabricated values while real data is loading.

Use skeletons.

------------------------------------------------------------------------

# 51. Implementation phases

## Phase 0 --- Backend audit

Map every endpoint, DTO, entity, calculation and authentication flow.

## Phase 1 --- Frontend architecture

Set up:

-   React/TypeScript/Vite if needed
-   API client
-   auth handling
-   routing
-   state/query layer
-   error handling

Use the existing frontend if one exists rather than rebuilding
unnecessarily.

## Phase 2 --- Earthy Explorer design system

Create:

-   colors
-   fonts
-   spacing
-   buttons
-   cards
-   forms
-   navigation
-   charts
-   metric components
-   animation primitives

## Phase 3 --- Global shell

Navbar/sidebar/bottom navigation/footer.

## Phase 4 --- Dashboard

Flagship page.

## Phase 5 --- Activity

Shifts, fuel, charging, expenses.

## Phase 6 --- Vehicle intelligence

Vehicles, mileage, maintenance, EV projection.

## Phase 7 --- Financial intelligence

Earnings, monthly ledger, growth, expenses, loans, EMI, prepayment.

## Phase 8 --- Benchmarks/platforms

## Phase 9 --- Documents

## Phase 10 --- Profile/auth/security

## Phase 11 --- Export/sync

## Phase 12 --- Motion polish

GSAP, Framer Motion, Lenis and micro-interactions.

## Phase 13 --- Mobile-first refinement

## Phase 14 --- Performance/accessibility

## Phase 15 --- End-to-end QA

------------------------------------------------------------------------

# 52. Testing

Verify real API behavior for:

### Auth

-   register
-   login
-   refresh
-   logout
-   password verification
-   protected endpoints

### Dashboard

-   daily
-   range
-   dashboard

### Shifts

-   create
-   list
-   update
-   delete

### Vehicles

-   list
-   create
-   update
-   activate
-   archive

### Fuel/charging

-   create
-   list
-   delete
-   mileage

### Expenses

-   create
-   list
-   delete
-   recurring
-   fixed allocation
-   maintenance rate

### Loans

-   list
-   create
-   schedule
-   summary
-   payment
-   prepayment simulation

### Monthly

-   manual
-   derived
-   growth

### Benchmarks

-   city benchmark
-   insufficient cohort

### Documents

-   upload
-   list
-   URL
-   delete
-   expiry state

### Profile

-   get
-   update
-   emergency contacts
-   security

### Export/sync

-   export
-   sync

------------------------------------------------------------------------

# 53. Responsive testing

Test:

``` text
390px
430px
768px
1024px
1280px
1440px
```

Pay special attention to:

-   dashboard charts
-   financial tables
-   forms
-   vehicle cards
-   document states
-   loan schedules

------------------------------------------------------------------------

# 54. Final quality bar

The finished product should feel like:

> **A premium operating system for a rider's work, vehicle and
> finances.**

Not:

> an expense tracker with a nice dashboard.

The hierarchy should be:

``` text
Dashboard       → editorial + intelligent
Vehicle         → automotive + visual
Earnings        → financial + analytical
Fuel            → operational + visual
EV              → futuristic + practical
Expenses        → clean financial
Loans           → trustworthy financial
Benchmarks      → intelligence
Documents       → utility
Profile         → warm personal
```

------------------------------------------------------------------------

# 55. Absolute rules

Do NOT:

-   rewrite the backend
-   change backend calculations
-   invent API endpoints
-   fabricate financial data
-   fabricate mileage
-   fabricate earnings
-   fabricate benchmarks
-   duplicate backend formulas unnecessarily
-   expose sensitive data
-   add heavy 3D unnecessarily
-   use obvious AI-looking images
-   put AI photography behind every chart
-   sacrifice mobile usability
-   sacrifice accessibility
-   make every page look identical
-   turn the product into a generic admin dashboard

------------------------------------------------------------------------

# 56. Final design principle

``` text
REAL BACKEND
      ↓
REAL RIDER DATA
      ↓
REAL FINANCIAL INTELLIGENCE
      ↓
EARTHY EXPLORER DESIGN
      ↓
REALISTIC AI PHOTOGRAPHY
      ↓
SUBTLE CINEMATIC MOTION
      ↓
MOBILE-FIRST USABILITY
      ↓
PERFORMANCE
```

TripMeter should ultimately feel like a product a serious
mobility/fintech startup could ship:

**beautiful enough to impress, practical enough to use every day, and
intelligent enough to make the rider's data genuinely useful.**
