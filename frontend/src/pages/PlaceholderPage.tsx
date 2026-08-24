import { Card, CardBody } from "@/components/ui/Card";

export function PlaceholderPage({ title, note }: { title: string; note?: string }) {
  return (
    <div className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-10">
      <h1 className="font-display text-3xl text-ivory">{title}</h1>
      <Card className="mt-6">
        <CardBody>
          <p className="text-sm text-stone">
            {note ?? "This section is being built next, following the Earthy Explorer master plan. It will use real TripMeter data — nothing here is fabricated in the meantime."}
          </p>
        </CardBody>
      </Card>
    </div>
  );
}
