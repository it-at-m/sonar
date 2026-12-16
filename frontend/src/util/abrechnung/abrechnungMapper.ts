import type {
  AbrechnungMastRequestDTO,
  AbrechnungMastResponseDTO,
  AbrechnungNutzungsobjektRequestDTO,
  AbrechnungNutzungsobjektResponseDTO,
  AbrechnungPositionRequestDTO,
  AbrechnungPositionResponseDTO,
  AbrechnungRequestDTO,
  AbrechnungResponseDTO,
} from "@/api/generated/sonar-backend";
import type { AbrechnungForm } from "@/types/abrechnung/AbrechnungForm";
import type { AbrechnungMastForm } from "@/types/abrechnung/AbrechnungMastForm";
import type { AbrechnungNutzungsobjektForm } from "@/types/abrechnung/AbrechnungNutzungsobjektForm";
import type { AbrechnungPositionForm } from "@/types/abrechnung/AbrechnungPositionForm";

import { ProjektAdresseRequestDTOArtEnum } from "@/api/generated/sonar-backend";
import {
  createAbrechnungNutzungsobjekt,
  uebernommenesNutzungsobjektId,
} from "@/util/abrechnung/abrechnungNutzungsobjektForm";
import { toAdresseRequestFields } from "@/util/common/adresseMapper";
import { toUnerlaubteNutzungRequestFields } from "@/util/common/unerlaubteNutzungMapper";
import { toIsoDateString } from "@/util/formatter";

export function toAbrechnungRequestDTO(
  abrechnung: AbrechnungForm
): AbrechnungRequestDTO {
  const abrechnungsArt = abrechnung.abrechnungsArt;
  if (abrechnungsArt === null) {
    throw new Error("Die Art der Abrechnung fehlt.");
  }
  const verwaltungsgebuehr = abrechnung.verwaltungsgebuehr;
  if (verwaltungsgebuehr === null) {
    throw new Error("Die Verwaltungsgebühr fehlt.");
  }

  const genutzt = abrechnung.zustellungsbevollmaechtigterGenutzt;
  return {
    geschaeftspartnerId: abrechnung.geschaeftspartnerId.trim(),
    zustellungsbevollmaechtigterGenutzt: genutzt,
    // Leftovers of a toggle switched back off are rejected, so they are dropped here.
    zustellungsbevollmaechtigterId: genutzt
      ? abrechnung.zustellungsbevollmaechtigterId.trim()
      : undefined,
    zustellungsbevollmaechtigterTyp: genutzt
      ? (abrechnung.zustellungsbevollmaechtigterTyp ?? undefined)
      : undefined,
    zeitraumVon: new Date(abrechnung.zeitraumVon),
    zeitraumBis: new Date(abrechnung.zeitraumBis),
    abrechnungsArt,
    verwaltungsgebuehr,
    nutzungsobjekte: abrechnung.nutzungsobjekte.map(toNutzungsobjektRequestDTO),
  };
}

function toNutzungsobjektRequestDTO(
  nutzungsobjekt: AbrechnungNutzungsobjektForm
): AbrechnungNutzungsobjektRequestDTO {
  return {
    id: uebernommenesNutzungsobjektId(nutzungsobjekt),
    ...toAdresseRequestFields(nutzungsobjekt),
    ...toUnerlaubteNutzungRequestFields(nutzungsobjekt),
    bemerkung: nutzungsobjekt.bemerkung.trim() || undefined,
    aufschlag50prozent: nutzungsobjekt.aufschlag50prozent,
    positionen: nutzungsobjekt.positionen.map(toPositionRequestDTO),
    masten: nutzungsobjekt.masten.map(toMastRequestDTO),
  };
}

export function toAbrechnungForm(
  abrechnung: AbrechnungResponseDTO
): AbrechnungForm {
  const nutzungsobjekte = (abrechnung.nutzungsobjekte ?? []).map(
    toNutzungsobjektForm
  );
  return {
    geschaeftspartnerId: abrechnung.geschaeftspartnerId ?? "",
    zustellungsbevollmaechtigterGenutzt:
      abrechnung.zustellungsbevollmaechtigterGenutzt ?? false,
    zustellungsbevollmaechtigterId:
      abrechnung.zustellungsbevollmaechtigterId ?? "",
    zustellungsbevollmaechtigterTyp:
      abrechnung.zustellungsbevollmaechtigterTyp ?? null,
    zeitraumVon: toIsoDateString(abrechnung.zeitraumVon),
    zeitraumBis: toIsoDateString(abrechnung.zeitraumBis),
    abrechnungsArt: abrechnung.abrechnungsArt ?? null,
    verwaltungsgebuehr: abrechnung.verwaltungsgebuehr ?? null,
    nutzungsobjekte:
      nutzungsobjekte.length > 0
        ? nutzungsobjekte
        : [createAbrechnungNutzungsobjekt()],
  };
}

function toNutzungsobjektForm(
  nutzungsobjekt: AbrechnungNutzungsobjektResponseDTO
): AbrechnungNutzungsobjektForm {
  return {
    id: crypto.randomUUID(),
    uebernahme: null,
    art: nutzungsobjekt.art ?? ProjektAdresseRequestDTOArtEnum.ADRESSE,
    adresse: nutzungsobjekt.adresse ?? "",
    hausnummerVon: nutzungsobjekt.hausnummerVon ?? "",
    hausnummerBis: nutzungsobjekt.hausnummerBis ?? "",
    flurstueck: nutzungsobjekt.flurstueck ?? "",
    gemarkung: nutzungsobjekt.gemarkung ?? "",
    nutzungen: nutzungsobjekt.nutzungen ?? [],
    nutzungSonstiges: nutzungsobjekt.nutzungSonstiges ?? "",
    unerlaubteNutzungVon: toIsoDateString(nutzungsobjekt.unerlaubteNutzungVon),
    unerlaubteNutzungBis: toIsoDateString(nutzungsobjekt.unerlaubteNutzungBis),
    tageUnerlaubteNutzung: nutzungsobjekt.tageUnerlaubteNutzung ?? null,
    bemerkung: nutzungsobjekt.bemerkung ?? "",
    aufschlag50prozent: nutzungsobjekt.aufschlag50prozent ?? false,
    positionen: (nutzungsobjekt.positionen ?? []).map(toPositionForm),
    masten: (nutzungsobjekt.masten ?? []).map(toMastForm),
  };
}

function toPositionForm(
  position: AbrechnungPositionResponseDTO
): AbrechnungPositionForm {
  return {
    id: crypto.randomUUID(),
    beginn: toIsoDateString(position.beginn),
    ende: toIsoDateString(position.ende),
    laenge: position.laenge ?? null,
    breite: position.breite ?? null,
    flaeche: position.flaeche ?? null,
  };
}

function toMastForm(mast: AbrechnungMastResponseDTO): AbrechnungMastForm {
  return {
    id: crypto.randomUUID(),
    beginn: toIsoDateString(mast.beginn),
    ende: toIsoDateString(mast.ende),
  };
}

function toPositionRequestDTO(
  position: AbrechnungPositionForm
): AbrechnungPositionRequestDTO {
  return {
    beginn: new Date(position.beginn),
    ende: new Date(position.ende),
    laenge: position.laenge ?? undefined,
    breite: position.breite ?? undefined,
    // The 0 fallback is used to ensure the type, but the backend will reject it.
    // The value is validated so this fallback should never actually be used.
    flaeche: position.flaeche ?? 0,
  };
}

function toMastRequestDTO(mast: AbrechnungMastForm): AbrechnungMastRequestDTO {
  return {
    beginn: new Date(mast.beginn),
    ende: new Date(mast.ende),
  };
}
