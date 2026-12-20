import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import type { components } from "./social.schema";
import { ApiError, socialApi } from "./client";

export type Profile = components["schemas"]["ProfileResponseDTO"];
export type Sharing = components["schemas"]["SharingResponseDTO"];
export type ProfileChange = components["schemas"]["ProfileUpdateDTO"];

/** Everything that comes from social-service */
export const socialKey = ["social"];
const profileKey = [...socialKey, "profile"];

/** The user's own profile, or null before they've made one */
export const useProfile = () => {
  return useQuery({
    queryKey: profileKey,
    queryFn: async () => {
      try {
        const { data } = await socialApi.GET("/api/profile");
        return data!;
      } catch (error) {
        if (error instanceof ApiError && error.status === 404) return null;
        throw error;
      }
    },
  });
};

/** Makes the profile the first time, and changes it after */
export const useSaveProfile = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (change: ProfileChange) => {
      const { data } = await socialApi.PUT("/api/profile", { body: change });
      return data!;
    },
    onSuccess: (profile) => queryClient.setQueryData(profileKey, profile),
  });
};

/** Turns one or more of what followers see on or off */
export const useUpdateSharing = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (change: Partial<Sharing>) => {
      const { data } = await socialApi.PATCH("/api/profile/sharing", {
        body: change,
      });
      return data!;
    },
    onSuccess: (profile) => queryClient.setQueryData(profileKey, profile),
  });
};
