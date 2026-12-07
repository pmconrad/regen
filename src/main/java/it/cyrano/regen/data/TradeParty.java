/* (C) 2024,2026 Peter Conrad <conrad@quisquis.de>
 *
 * This file is part of ReGen.
 *
 * ReGen is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * ReGen is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Foobar.  If not, see <http://www.gnu.org/licenses/>.
 */
package it.cyrano.regen.data;

import lombok.Getter;
import lombok.Setter;
import org.mustangproject.DirectDebit;

import javax.annotation.Nullable;
import java.util.List;

@Getter
@Setter
public class TradeParty {
    @Nullable private String ID;
    @Nullable private SchemeId globalID;
    @Nullable private LegalOrganization legalOrganisation;
    @Nullable private String name;
    @Nullable private Contact contact;
    @Nullable private String eMail;
    @Nullable private String street;
    @Nullable private String additionalAddress;
    @Nullable private String additionalAddressExtension;
    @Nullable private String country;
    @Nullable private String ZIP;
    @Nullable private String location;
    @Nullable private String taxID;
    @Nullable private String VATID;
    @Nullable private List<BankDetails> banks;
    @Nullable private List<DirectDebit> debitDetails;
    @Nullable private SchemeId uriUniversalCommunicationId;

    public org.mustangproject.TradeParty get() {
        var party = new org.mustangproject.TradeParty();
        party.setID(ID);
        if (globalID != null) { party.addGlobalID(globalID.get()); }
        if (legalOrganisation != null) { party.setLegalOrganisation(legalOrganisation.get()); }
        party.setName(name);
        if (contact != null) { party.setContact(contact.get()); }
        party.setEmail(eMail);
        party.setStreet(street);
        party.setAdditionalAddress(additionalAddress);
        party.setAdditionalAddressExtension(additionalAddressExtension);
        party.setCountry(country);
        party.setZIP(ZIP);
        party.setLocation(location);
        if (taxID != null) { party.addTaxID(taxID); }
        if (VATID != null) { party.addVATID(VATID); }
        if (uriUniversalCommunicationId != null) { party.addUriUniversalCommunicationID(uriUniversalCommunicationId.get()); }
        if (banks != null) { banks.stream().map(BankDetails::get).forEach(party::addBankDetails); }
        if (debitDetails != null) { debitDetails.forEach(party::addDebitDetails); }
        return party;
    }
}
