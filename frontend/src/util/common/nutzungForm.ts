import {
  ProjektAdresseRequestDTONutzungenEnum,
  ProjektRequestDTOProjektArtEnum,
} from "@/api/generated/sonar-backend";

export function preselectedNutzungen(
  projektArt: ProjektRequestDTOProjektArtEnum
): ProjektAdresseRequestDTONutzungenEnum[] {
  return projektArt === ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    ? [ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG]
    : [];
}
