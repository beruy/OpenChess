#!/usr/bin/env python3
"""
Every Nobel laureate in physics (1901-2026), with the year and a one-line summary of the prize
(our own words, not the Nobel committee's citation).

Writes:
  tools/nobel_laureates.csv   id, name, year(s), reason  (the list given to the artist)
  app/src/main/java/com/berna/openchess/data/NobelLaureates.kt

The id is the person's name in lower case ASCII with underscores; picture files use it:
bust_ivory_<id>.png and bust_bronze_<id>.png.
"""
import csv
import os
import re
import unicodedata

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# (year, name, reason). John Bardeen appears twice and becomes one person with two years.
PRIZES = [
    (1901, "Wilhelm Röntgen", "discovered X-rays"),
    (1902, "Hendrik Lorentz", "theory of how magnetism affects radiation"),
    (1902, "Pieter Zeeman", "splitting of spectral lines in a magnetic field"),
    (1903, "Henri Becquerel", "discovered radioactivity"),
    (1903, "Pierre Curie", "research on radioactivity with Marie Curie"),
    (1903, "Marie Curie", "research on radioactivity with Pierre Curie"),
    (1904, "Lord Rayleigh", "densities of gases and the discovery of argon"),
    (1905, "Philipp Lenard", "research on cathode rays"),
    (1906, "J. J. Thomson", "conduction of electricity through gases; the electron"),
    (1907, "Albert A. Michelson", "precision optical instruments and measurements"),
    (1908, "Gabriel Lippmann", "colour photography by interference"),
    (1909, "Guglielmo Marconi", "wireless telegraphy"),
    (1909, "Ferdinand Braun", "wireless telegraphy"),
    (1910, "Johannes Diderik van der Waals", "equation of state for gases and liquids"),
    (1911, "Wilhelm Wien", "laws of heat radiation"),
    (1912, "Gustaf Dalén", "automatic regulators for lighthouses and buoys"),
    (1913, "Heike Kamerlingh Onnes", "low-temperature physics and liquid helium"),
    (1914, "Max von Laue", "X-ray diffraction by crystals"),
    (1915, "William Henry Bragg", "crystal structures analysed with X-rays"),
    (1915, "William Lawrence Bragg", "crystal structures analysed with X-rays"),
    (1917, "Charles Glover Barkla", "characteristic X-rays of the elements"),
    (1918, "Max Planck", "discovered energy quanta"),
    (1919, "Johannes Stark", "Doppler effect in canal rays; spectral lines split by electric fields"),
    (1920, "Charles Édouard Guillaume", "nickel-steel alloys for precision measurement"),
    (1921, "Albert Einstein", "the law of the photoelectric effect"),
    (1922, "Niels Bohr", "structure of atoms and the radiation they emit"),
    (1923, "Robert A. Millikan", "the elementary charge and the photoelectric effect"),
    (1924, "Manne Siegbahn", "X-ray spectroscopy"),
    (1925, "James Franck", "laws of electrons colliding with atoms"),
    (1925, "Gustav Hertz", "laws of electrons colliding with atoms"),
    (1926, "Jean Perrin", "the discontinuous structure of matter"),
    (1927, "Arthur Compton", "discovered the Compton effect"),
    (1927, "C. T. R. Wilson", "the cloud chamber"),
    (1928, "Owen Willans Richardson", "thermionic emission"),
    (1929, "Louis de Broglie", "the wave nature of electrons"),
    (1930, "C. V. Raman", "scattering of light; the Raman effect"),
    (1932, "Werner Heisenberg", "creating quantum mechanics"),
    (1933, "Erwin Schrödinger", "new forms of atomic theory"),
    (1933, "Paul Dirac", "new forms of atomic theory"),
    (1935, "James Chadwick", "discovered the neutron"),
    (1936, "Victor Franz Hess", "discovered cosmic radiation"),
    (1936, "Carl David Anderson", "discovered the positron"),
    (1937, "Clinton Davisson", "diffraction of electrons by crystals"),
    (1937, "George Paget Thomson", "diffraction of electrons by crystals"),
    (1938, "Enrico Fermi", "new radioactive elements and nuclear reactions with slow neutrons"),
    (1939, "Ernest Lawrence", "invented the cyclotron"),
    (1943, "Otto Stern", "molecular beams and the magnetic moment of the proton"),
    (1944, "Isidor Isaac Rabi", "resonance method for magnetic properties of nuclei"),
    (1945, "Wolfgang Pauli", "the exclusion principle"),
    (1946, "Percy Williams Bridgman", "physics at very high pressures"),
    (1947, "Edward Victor Appleton", "physics of the upper atmosphere; the Appleton layer"),
    (1948, "Patrick Blackett", "cloud chamber discoveries in nuclear physics and cosmic rays"),
    (1949, "Hideki Yukawa", "predicted mesons from the theory of nuclear forces"),
    (1950, "Cecil Powell", "photographic study of nuclear processes; discovered mesons"),
    (1951, "John Cockcroft", "split atomic nuclei with accelerated particles"),
    (1951, "Ernest Walton", "split atomic nuclei with accelerated particles"),
    (1952, "Felix Bloch", "nuclear magnetic precision measurements (NMR)"),
    (1952, "Edward Mills Purcell", "nuclear magnetic precision measurements (NMR)"),
    (1953, "Frits Zernike", "the phase-contrast microscope"),
    (1954, "Max Born", "the statistical interpretation of the wave function"),
    (1954, "Walther Bothe", "the coincidence method"),
    (1955, "Willis Lamb", "fine structure of the hydrogen spectrum"),
    (1955, "Polykarp Kusch", "the magnetic moment of the electron"),
    (1956, "William Shockley", "semiconductors and the transistor"),
    (1956, "John Bardeen", "semiconductors and the transistor"),
    (1956, "Walter Brattain", "semiconductors and the transistor"),
    (1957, "Chen Ning Yang", "showed that parity can be violated"),
    (1957, "Tsung-Dao Lee", "showed that parity can be violated"),
    (1958, "Pavel Cherenkov", "discovered and explained the Cherenkov effect"),
    (1958, "Ilya Frank", "discovered and explained the Cherenkov effect"),
    (1958, "Igor Tamm", "discovered and explained the Cherenkov effect"),
    (1959, "Emilio Segrè", "discovered the antiproton"),
    (1959, "Owen Chamberlain", "discovered the antiproton"),
    (1960, "Donald A. Glaser", "invented the bubble chamber"),
    (1961, "Robert Hofstadter", "electron scattering and the structure of nucleons"),
    (1961, "Rudolf Mössbauer", "resonance absorption of gamma rays; the Mössbauer effect"),
    (1962, "Lev Landau", "theories of condensed matter, especially liquid helium"),
    (1963, "Eugene Wigner", "symmetry principles in nuclear and particle physics"),
    (1963, "Maria Goeppert Mayer", "the nuclear shell structure"),
    (1963, "J. Hans D. Jensen", "the nuclear shell structure"),
    (1964, "Charles H. Townes", "quantum electronics: the maser and the laser"),
    (1964, "Nikolay Basov", "quantum electronics: the maser and the laser"),
    (1964, "Alexander Prokhorov", "quantum electronics: the maser and the laser"),
    (1965, "Sin-Itiro Tomonaga", "quantum electrodynamics"),
    (1965, "Julian Schwinger", "quantum electrodynamics"),
    (1965, "Richard Feynman", "quantum electrodynamics"),
    (1966, "Alfred Kastler", "optical pumping of atoms"),
    (1967, "Hans Bethe", "nuclear reactions and how stars produce energy"),
    (1968, "Luis Alvarez", "resonance particles found with the hydrogen bubble chamber"),
    (1969, "Murray Gell-Mann", "classifying elementary particles"),
    (1970, "Hannes Alfvén", "magnetohydrodynamics"),
    (1970, "Louis Néel", "antiferromagnetism and ferrimagnetism"),
    (1971, "Dennis Gabor", "invented holography"),
    (1972, "John Bardeen", "the BCS theory of superconductivity"),
    (1972, "Leon Cooper", "the BCS theory of superconductivity"),
    (1972, "John Robert Schrieffer", "the BCS theory of superconductivity"),
    (1973, "Leo Esaki", "tunnelling in semiconductors"),
    (1973, "Ivar Giaever", "tunnelling in superconductors"),
    (1973, "Brian Josephson", "the Josephson effects"),
    (1974, "Martin Ryle", "radio astronomy and aperture synthesis"),
    (1974, "Antony Hewish", "radio astronomy and the discovery of pulsars"),
    (1975, "Aage Bohr", "collective motion and particle motion in atomic nuclei"),
    (1975, "Ben Mottelson", "collective motion and particle motion in atomic nuclei"),
    (1975, "James Rainwater", "collective motion and particle motion in atomic nuclei"),
    (1976, "Burton Richter", "discovered the J/psi particle"),
    (1976, "Samuel C. C. Ting", "discovered the J/psi particle"),
    (1977, "Philip W. Anderson", "electronic structure of magnetic and disordered systems"),
    (1977, "Nevill Mott", "electronic structure of magnetic and disordered systems"),
    (1977, "John Hasbrouck van Vleck", "electronic structure of magnetic and disordered systems"),
    (1978, "Pyotr Kapitsa", "low-temperature physics"),
    (1978, "Arno Penzias", "discovered the cosmic microwave background"),
    (1978, "Robert Woodrow Wilson", "discovered the cosmic microwave background"),
    (1979, "Sheldon Glashow", "unified the weak and electromagnetic forces"),
    (1979, "Abdus Salam", "unified the weak and electromagnetic forces"),
    (1979, "Steven Weinberg", "unified the weak and electromagnetic forces"),
    (1980, "James Cronin", "CP violation in neutral kaon decays"),
    (1980, "Val Fitch", "CP violation in neutral kaon decays"),
    (1981, "Nicolaas Bloembergen", "laser spectroscopy"),
    (1981, "Arthur Leonard Schawlow", "laser spectroscopy"),
    (1981, "Kai Siegbahn", "high-resolution electron spectroscopy"),
    (1982, "Kenneth G. Wilson", "critical phenomena and phase transitions"),
    (1983, "Subrahmanyan Chandrasekhar", "the structure and evolution of stars"),
    (1983, "William Alfred Fowler", "nuclear reactions that form the elements"),
    (1984, "Carlo Rubbia", "discovered the W and Z bosons"),
    (1984, "Simon van der Meer", "discovered the W and Z bosons"),
    (1985, "Klaus von Klitzing", "the quantized Hall effect"),
    (1986, "Ernst Ruska", "the electron microscope"),
    (1986, "Gerd Binnig", "the scanning tunnelling microscope"),
    (1986, "Heinrich Rohrer", "the scanning tunnelling microscope"),
    (1987, "J. Georg Bednorz", "superconductivity in ceramic materials"),
    (1987, "K. Alexander Müller", "superconductivity in ceramic materials"),
    (1988, "Leon M. Lederman", "the neutrino beam method and the muon neutrino"),
    (1988, "Melvin Schwartz", "the neutrino beam method and the muon neutrino"),
    (1988, "Jack Steinberger", "the neutrino beam method and the muon neutrino"),
    (1989, "Norman F. Ramsey", "the separated oscillatory fields method; atomic clocks"),
    (1989, "Hans Georg Dehmelt", "the ion trap technique"),
    (1989, "Wolfgang Paul", "the ion trap technique"),
    (1990, "Jerome I. Friedman", "electron scattering that revealed quarks"),
    (1990, "Henry W. Kendall", "electron scattering that revealed quarks"),
    (1990, "Richard E. Taylor", "electron scattering that revealed quarks"),
    (1991, "Pierre-Gilles de Gennes", "order in liquid crystals and polymers"),
    (1992, "Georges Charpak", "the multiwire proportional chamber"),
    (1993, "Russell Alan Hulse", "discovered a binary pulsar"),
    (1993, "Joseph Hooton Taylor Jr.", "discovered a binary pulsar"),
    (1994, "Bertram Brockhouse", "neutron spectroscopy"),
    (1994, "Clifford Shull", "neutron diffraction"),
    (1995, "Martin L. Perl", "discovered the tau lepton"),
    (1995, "Frederick Reines", "detected the neutrino"),
    (1996, "David M. Lee", "superfluidity in helium-3"),
    (1996, "Douglas D. Osheroff", "superfluidity in helium-3"),
    (1996, "Robert C. Richardson", "superfluidity in helium-3"),
    (1997, "Steven Chu", "cooling and trapping atoms with laser light"),
    (1997, "Claude Cohen-Tannoudji", "cooling and trapping atoms with laser light"),
    (1997, "William Daniel Phillips", "cooling and trapping atoms with laser light"),
    (1998, "Robert B. Laughlin", "the fractional quantum Hall effect"),
    (1998, "Horst Ludwig Störmer", "the fractional quantum Hall effect"),
    (1998, "Daniel C. Tsui", "the fractional quantum Hall effect"),
    (1999, "Gerard 't Hooft", "the quantum structure of electroweak interactions"),
    (1999, "Martinus J. G. Veltman", "the quantum structure of electroweak interactions"),
    (2000, "Zhores Alferov", "semiconductor heterostructures"),
    (2000, "Herbert Kroemer", "semiconductor heterostructures"),
    (2000, "Jack Kilby", "the integrated circuit"),
    (2001, "Eric Allin Cornell", "Bose-Einstein condensation"),
    (2001, "Wolfgang Ketterle", "Bose-Einstein condensation"),
    (2001, "Carl Wieman", "Bose-Einstein condensation"),
    (2002, "Raymond Davis Jr.", "detected cosmic neutrinos"),
    (2002, "Masatoshi Koshiba", "detected cosmic neutrinos"),
    (2002, "Riccardo Giacconi", "discovered cosmic X-ray sources"),
    (2003, "Alexei Abrikosov", "theory of superconductors and superfluids"),
    (2003, "Vitaly Ginzburg", "theory of superconductors and superfluids"),
    (2003, "Anthony James Leggett", "theory of superconductors and superfluids"),
    (2004, "David Gross", "asymptotic freedom in the strong interaction"),
    (2004, "H. David Politzer", "asymptotic freedom in the strong interaction"),
    (2004, "Frank Wilczek", "asymptotic freedom in the strong interaction"),
    (2005, "Roy J. Glauber", "quantum theory of optical coherence"),
    (2005, "John L. Hall", "laser precision spectroscopy and the optical frequency comb"),
    (2005, "Theodor W. Hänsch", "laser precision spectroscopy and the optical frequency comb"),
    (2006, "John C. Mather", "the blackbody spectrum and anisotropy of the cosmic microwave background"),
    (2006, "George F. Smoot", "the blackbody spectrum and anisotropy of the cosmic microwave background"),
    (2007, "Albert Fert", "giant magnetoresistance"),
    (2007, "Peter Grünberg", "giant magnetoresistance"),
    (2008, "Yoichiro Nambu", "spontaneous symmetry breaking in particle physics"),
    (2008, "Makoto Kobayashi", "broken symmetry that predicts three families of quarks"),
    (2008, "Toshihide Maskawa", "broken symmetry that predicts three families of quarks"),
    (2009, "Charles K. Kao", "light transmission in optical fibres"),
    (2009, "Willard S. Boyle", "the CCD image sensor"),
    (2009, "George E. Smith", "the CCD image sensor"),
    (2010, "Andre Geim", "experiments on graphene"),
    (2010, "Konstantin Novoselov", "experiments on graphene"),
    (2011, "Saul Perlmutter", "the accelerating expansion of the universe"),
    (2011, "Brian P. Schmidt", "the accelerating expansion of the universe"),
    (2011, "Adam G. Riess", "the accelerating expansion of the universe"),
    (2012, "Serge Haroche", "measuring and manipulating single quantum systems"),
    (2012, "David J. Wineland", "measuring and manipulating single quantum systems"),
    (2013, "François Englert", "the mechanism that gives particles mass (Higgs)"),
    (2013, "Peter Higgs", "the mechanism that gives particles mass (Higgs)"),
    (2014, "Isamu Akasaki", "efficient blue light-emitting diodes"),
    (2014, "Hiroshi Amano", "efficient blue light-emitting diodes"),
    (2014, "Shuji Nakamura", "efficient blue light-emitting diodes"),
    (2015, "Takaaki Kajita", "neutrino oscillations: neutrinos have mass"),
    (2015, "Arthur B. McDonald", "neutrino oscillations: neutrinos have mass"),
    (2016, "David J. Thouless", "topological phase transitions and phases of matter"),
    (2016, "F. Duncan M. Haldane", "topological phase transitions and phases of matter"),
    (2016, "J. Michael Kosterlitz", "topological phase transitions and phases of matter"),
    (2017, "Rainer Weiss", "LIGO and the observation of gravitational waves"),
    (2017, "Barry C. Barish", "LIGO and the observation of gravitational waves"),
    (2017, "Kip S. Thorne", "LIGO and the observation of gravitational waves"),
    (2018, "Arthur Ashkin", "optical tweezers"),
    (2018, "Gérard Mourou", "high-intensity, ultra-short laser pulses"),
    (2018, "Donna Strickland", "high-intensity, ultra-short laser pulses"),
    (2019, "James Peebles", "theoretical discoveries in physical cosmology"),
    (2019, "Michel Mayor", "discovered an exoplanet orbiting a Sun-like star"),
    (2019, "Didier Queloz", "discovered an exoplanet orbiting a Sun-like star"),
    (2020, "Roger Penrose", "black hole formation follows from general relativity"),
    (2020, "Reinhard Genzel", "a supermassive compact object at the centre of our galaxy"),
    (2020, "Andrea Ghez", "a supermassive compact object at the centre of our galaxy"),
    (2021, "Syukuro Manabe", "physical modelling of Earth's climate and global warming"),
    (2021, "Klaus Hasselmann", "physical modelling of Earth's climate and global warming"),
    (2021, "Giorgio Parisi", "disorder and fluctuations in physical systems"),
    (2022, "Alain Aspect", "experiments with entangled photons and quantum information"),
    (2022, "John Clauser", "experiments with entangled photons and quantum information"),
    (2022, "Anton Zeilinger", "experiments with entangled photons and quantum information"),
    (2023, "Pierre Agostini", "attosecond pulses of light for studying electrons"),
    (2023, "Ferenc Krausz", "attosecond pulses of light for studying electrons"),
    (2023, "Anne L'Huillier", "attosecond pulses of light for studying electrons"),
    (2024, "John Hopfield", "foundations of machine learning with artificial neural networks"),
    (2024, "Geoffrey Hinton", "foundations of machine learning with artificial neural networks"),
    (2025, "John Clarke", "macroscopic quantum tunnelling and energy quantisation in an electric circuit"),
    (2025, "Michel Devoret", "macroscopic quantum tunnelling and energy quantisation in an electric circuit"),
    (2025, "John M. Martinis", "macroscopic quantum tunnelling and energy quantisation in an electric circuit"),
    (2026, "Francis Halzen", "the IceCube neutrino observatory and high-energy neutrinos from space"),
]

WOMEN = {"Marie Curie", "Maria Goeppert Mayer", "Donna Strickland", "Andrea Ghez", "Anne L'Huillier"}


def slug(name):
    s = unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode()
    s = s.lower().replace("'", "")
    s = re.sub(r"[^a-z0-9]+", "_", s).strip("_")
    return s


def people():
    out = {}
    for year, name, reason in PRIZES:
        if name in out:
            out[name]["years"].append(year)
            out[name]["reasons"].append(reason)
        else:
            out[name] = {"id": slug(name), "name": name, "years": [year], "reasons": [reason]}
    return list(out.values())


def kotlin_string(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def main():
    ps = people()
    ids = [p["id"] for p in ps]
    assert len(ids) == len(set(ids)), "duplicate ids"
    with open(os.path.join(ROOT, "tools", "nobel_laureates.csv"), "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["id", "name", "nobel_year", "prize_for"])
        for p in ps:
            w.writerow([p["id"], p["name"], " and ".join(map(str, p["years"])), "; ".join(p["reasons"])])
    kt = os.path.join(ROOT, "app", "src", "main", "java", "com", "berna", "openchess", "data", "NobelLaureates.kt")
    with open(kt, "w", encoding="utf-8") as f:
        f.write("package com.berna.openchess.data\n\n")
        f.write("/** Generated by tools/nobel_laureates.py: every Nobel laureate in physics, 1901-2026. */\n")
        f.write("object NobelLaureates {\n    val all: List<NobelLaureate> = listOf(\n")
        rows = []
        for p in ps:
            years = ", ".join(map(str, p["years"]))
            reason = " / ".join(p["reasons"]) if len(set(p["reasons"])) > 1 else p["reasons"][0]
            rows.append(f'        NobelLaureate({kotlin_string(p["id"])}, {kotlin_string(p["name"])}, listOf({years}), {kotlin_string(reason)})')
        f.write(",\n".join(rows))
        f.write("\n    )\n\n    private val byId = all.associateBy { it.id }\n\n")
        f.write("    fun get(id: String): NobelLaureate? = byId[id]\n}\n")
    print(len(PRIZES), "prizes to laureates,", len(ps), "people,", len({y for y, _, _ in PRIZES}), "years,",
          sum(1 for p in ps if p["name"] in WOMEN), "women")


if __name__ == "__main__":
    main()
