import { QueryClient } from "@tanstack/react-query";
import { ApiRequestError } from "./api/client";

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      // Every request goes through axios, which rejects on its own the moment a
      // connection fails. (Offline creates are queued separately by
      // lib/offline/offlineQueue; queries still need real error states.) TanStack Query's
      // default 'online' networkMode instead leaves failed queries "paused"
      // (status: pending, neither loading nor error) until it sees a browser
      // online event, which can silently strand pages in a fake empty/zero state.
      // 'always' forces every failure to settle into a real error instead.
      networkMode: "always",
      retry: (failureCount, error) => {
        if (error instanceof ApiRequestError && [401, 403, 404].includes(error.status)) return false;
        return failureCount < 2;
      },
    },
    mutations: {
      networkMode: "always",
    },
  },
});
