import { useState, type FormEvent } from "react";
import { useTranslation } from "react-i18next";
import { useSaveProfile, type Profile } from "@/api/social";
import { ErrorMessage } from "@/components/ErrorMessage";
import { Field } from "@/components/Field";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

type Props = {
  /** Missing when the profile is being made */
  profile?: Profile;
  onSaved?: () => void;
};

/** Name, handle and a few words. The backend says when a handle is taken or can't be used. */
export const ProfileForm = ({ profile, onSaved }: Props) => {
  const { t } = useTranslation();
  const save = useSaveProfile();
  const [displayName, setDisplayName] = useState(profile?.displayName ?? "");
  const [handle, setHandle] = useState(profile?.handle ?? "");
  const [bio, setBio] = useState(profile?.bio ?? "");

  const submit = (event: FormEvent) => {
    event.preventDefault();
    save.mutate({ displayName, handle, bio }, { onSuccess: () => onSaved?.() });
  };

  return (
    <form className="grid gap-4" onSubmit={submit}>
      <Field label={t("profile.name")}>
        {(ids) => (
          <Input
            {...ids}
            value={displayName}
            maxLength={60}
            onChange={(event) => setDisplayName(event.target.value)}
            required
          />
        )}
      </Field>
      <Field label={t("profile.handle")} hint={t("profile.handleHint")}>
        {(ids) => (
          <div className="flex items-center gap-1.5">
            <span className="text-muted-foreground" aria-hidden>
              @
            </span>
            <Input
              {...ids}
              value={handle}
              maxLength={31}
              autoCapitalize="none"
              autoCorrect="off"
              spellCheck={false}
              onChange={(event) => setHandle(event.target.value)}
              required
            />
          </div>
        )}
      </Field>
      <Field label={t("profile.bio")} hint={t("profile.bioHint")}>
        {(ids) => (
          <textarea
            {...ids}
            rows={3}
            maxLength={300}
            value={bio}
            onChange={(event) => setBio(event.target.value)}
            className="w-full rounded-lg border border-input bg-transparent px-3 py-2"
          />
        )}
      </Field>
      <ErrorMessage error={save.error} />
      <Button
        type="submit"
        className="justify-self-start"
        disabled={save.isPending}
      >
        {t(
          save.isPending
            ? "profile.saving"
            : profile
              ? "profile.save"
              : "profile.make",
        )}
      </Button>
    </form>
  );
};
