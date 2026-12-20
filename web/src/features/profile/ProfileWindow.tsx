import { useTranslation } from "react-i18next";
import { useLocation, useNavigate } from "react-router";
import { useProfile } from "@/api/social";
import { QueryState } from "@/components/QueryState";
import { Window } from "@/components/Window";
import { ProfileForm } from "./ProfileForm";

/** Changing the name, handle or the few words about yourself */
export const ProfileWindow = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { search } = useLocation();
  const profile = useProfile();
  const close = () =>
    navigate({ pathname: "/profile", search }, { preventScrollReset: true });

  return (
    <Window title={t("profile.edit")} onClose={close}>
      <QueryState query={profile}>
        {(found) => (
          <ProfileForm profile={found ?? undefined} onSaved={close} />
        )}
      </QueryState>
    </Window>
  );
};
