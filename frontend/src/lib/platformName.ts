import type { PlatformResponse } from "./api/types";

export function platformNameFor(platforms: PlatformResponse[] | undefined, platformId: string): string {
  return platforms?.find((p) => p.id === platformId)?.displayName ?? "Platform";
}
