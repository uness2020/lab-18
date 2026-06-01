# Lab 18 – ViewModel + LiveData : Comprendre et maîtriser la survie aux rotations

## Objectifs

- Comprendre pourquoi une variable classique est **perdue** à chaque rotation d'écran
- Voir la **limite** de `onSaveInstanceState()` (ancienne méthode)
- Maîtriser **ViewModel** (survit à la destruction/re-création de l'Activity)
- Maîtriser **LiveData** (lifecycle-aware : mise à jour de l'UI seulement quand l'Activity est active)
- Découvrir les concepts internes : `LifecycleOwner`, `Observer`, `ViewModelStore`, `MutableLiveData` vs `LiveData`, `setValue` vs `postValue`
- Appliquer les bonnes pratiques Android 2026 (Jetpack 2.10.0)

## Structure du projet

```
ViewModelLiveDataDemoEnrichi/
├── build.gradle                 # Projet Gradle (root)
├── settings.gradle
├── gradle.properties
├── gradle/wrapper/
├── app/
│   ├── build.gradle             # Dépendances (ViewModel 2.10.0, LiveData 2.10.0)
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/viewmodellivedatademoenrichi/
│       │   ├── MainActivity.java          # PARTIE 2 – AVEC ViewModel + LiveData
│       │   ├── MainActivityClassic.java   # PARTIE 1 – SANS ViewModel (problème)
│       │   └── CounterViewModel.java      # ViewModel personnalisé
│       └── res/
│           ├── layout/activity_main.xml
│           ├── values/strings.xml, colors.xml, themes.xml
│           └── values-night/themes.xml
```

---

## Théorie : que se passe-t-il quand on tourne l'écran ?

1. Android **détruit** l'Activity actuelle (`onDestroy`, `onSaveInstanceState`)
2. Il en **recrée** une nouvelle (`onCreate`)
3. **Toutes les variables d'instance** de l'Activity sont perdues
4. `onSaveInstanceState` : solution limitée (types primitifs seulement, pas d'objets complexes, pas de threads)
5. **ViewModel** : Android le garde en mémoire dans un `ViewModelStore` lié au `LifecycleOwner`. Il survit à la rotation et même à la destruction temporaire
6. **LiveData** : observable lifecycle-aware. Il ne met à jour l'UI que si l'Activity est en état `STARTED` ou `RESUMED` → zéro crash, zéro memory leak

---

## Partie 1 : Version SANS ViewModel (Le problème)

**Fichier :** `MainActivityClassic.java`

```java
private int count = 0;  // ← perdue à la rotation !
```

- La variable `count` est une variable d'instance classique
- `onSaveInstanceState` sauvegarde `count` dans un `Bundle` (limité aux primitifs)
- `onCreate` restaure la valeur via `savedInstanceState.getInt("count_key", 0)`

**Démonstration du problème :**
1. Lancez l'app
2. Incrémentez le compteur (ex: 10 fois)
3. Tournez l'écran (Ctrl+F11)
4. **Le compteur revient à 0** – sauf si `onSaveInstanceState` a bien été appelé

**Limites de `onSaveInstanceState` :**
- Types primitifs seulement (int, String, boolean...)
- Pas d'objets complexes (LiveData, Room, listes...)
- Pas de gestion de threads
- Nécessite du code manuel dans chaque Activity

---

## Partie 2 : Version AVEC ViewModel + LiveData (La solution)

### CounterViewModel.java

```java
public class CounterViewModel extends ViewModel {
    private final MutableLiveData<Integer> countLiveData = new MutableLiveData<>();

    // setValue() → thread principal
    // postValue() → thread background
}
```

- `extends ViewModel` → Android garde l'instance dans le `ViewModelStore` de l'Activity
- `MutableLiveData` → modifiable uniquement dans le ViewModel (sécurité)
- `LiveData<Integer> getCount()` → exposé en lecture seule à l'Activity
- Pas besoin de `onSaveInstanceState` ici

### MainActivity.java (refactorisée)

```java
viewModel = new ViewModelProvider(this).get(CounterViewModel.class);

viewModel.getCount().observe(this, new Observer<Integer>() {
    @Override
    public void onChanged(Integer newCount) {
        tvCount.setText(String.valueOf(newCount));
    }
});
```

- `ViewModelProvider(this)` → utilise le `ViewModelStoreOwner` de l'Activity
- `.observe(this, ...)` → l'observer est automatiquement supprimé quand l'Activity est détruite → **zéro leak**
- Rotation = nouvelle Activity mais **même ViewModel** → données intactes

### Schéma de fonctionnement

```
Rotation d'écran
      │
      ▼
┌─────────────────────┐
│  Activity (ancienne) │─── onDestroy() ──┐
│  MainActivity.java   │                  │
└─────────────────────┘                  │
                                         │
                              ViewModelStore
                              (conservé par le
                              LifecycleOwner)
                                         │
┌─────────────────────┐                  │
│  Activity (nouvelle) │◄─── onCreate() ──┘
│  MainActivity.java   │─── observe() ──► LiveData met à jour l'UI
└─────────────────────┘
```

---

## Concepts clés

| Concept | Explication |
|---------|-------------|
| **LifecycleOwner** | Interface que les Activity/Fragment implémentent. Fournit le cycle de vie. |
| **Observer** | Interface callback : `onChanged(T data)` est appelé quand le LiveData change. |
| **ViewModelStore** | Stockage qui conserve les ViewModel pendant la destruction de l'Activity. |
| **MutableLiveData** | Version modifiable de LiveData (setValue / postValue). |
| **LiveData** | Version lecture seule (getValue, observe). |
| **setValue()** | Met à jour la valeur sur le thread principal. |
| **postValue()** | Met à jour la valeur depuis un thread background (posté sur le main thread). |

---

## Tests à réaliser

1. **Rotation simple** : Lancez la version ViewModel → incrémentez 15 fois → rotation → compteur intact
2. **Rotation + changement de thème** : Basculez entre thème clair/sombre en tournant
3. **Process death** : `adb shell am kill com.example.viewmodellivedatademoenrichi` → relancez → compteur toujours là
4. **Sans LiveData** : Commentez `.observe()` → l'UI ne se met plus à jour automatiquement

---

## Tableau comparatif

| Critère | Version SANS (Partie 1) | Version AVEC (Partie 2) |
|---------|------------------------|------------------------|
| Survie rotation | Non (sauf onSaveInstanceState) | Oui (ViewModelStore) |
| Mise à jour UI automatique | Manuelle (`updateUI()`) | Oui (LiveData + Observer) |
| Gestion thread principal | Risque de crash | setValue/postValue sécurisé |
| Code propre (MVVM) | Mélangé (logique dans l'Activity) | Séparé (ViewModel = logique) |
| Support objets complexes | Non (Bundle limité) | Oui (LiveData accepte tout type) |
| Lifecycle-aware | Non | Oui (pas de mise à jour quand détruit) |

---

## Bonus

### Bonus 1 – `postValue` depuis un thread background

Dans `CounterViewModel.java` :

```java
public void incrementFromBackground() {
    new Thread(() -> {
        Integer current = countLiveData.getValue();
        if (current != null) {
            countLiveData.postValue(current + 1);
        }
    }).start();
}
```

`postValue()` est **thread-safe** : il poste la mise à jour sur le thread principal.

### Bonus 2 – SavedStateHandle (persistance après kill processus)

Pour survivre même à un kill processus, utilisez `SavedStateHandle` dans votre ViewModel :

```java
public CounterViewModel(SavedStateHandle handle) {
    this.savedStateHandle = handle;
    Integer saved = handle.get("count");
    countLiveData.setValue(saved != null ? saved : 0);
}
```

Puis instanciez avec :
```java
viewModel = new ViewModelProvider(
    this,
    new SavedStateViewModelFactory(getApplication(), this)
).get(CounterViewModel.class);
```

---

## Dépendances (build.gradle)

```groovy
def lifecycle_version = "2.10.0"

implementation "androidx.lifecycle:lifecycle-viewmodel:$lifecycle_version"
implementation "androidx.lifecycle:lifecycle-livedata:$lifecycle_version"
```

---

## Auteur

Lab 18 – Programmation Mobile Android (Java) – 2026
