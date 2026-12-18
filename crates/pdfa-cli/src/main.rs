use anyhow::Result;
use clap::Parser;
use pdfa_cli::{commands, Cli, Commands};

fn main() -> Result<()> {
    env_logger::init_from_env(env_logger::Env::default().default_filter_or("info"));

    let cli = Cli::parse();

    let result = match cli.command {
        Commands::Convert {
            input,
            output,
            level,
            embed_fonts,
            compress,
            color_profile,
            title,
            author,
            subject,
            creator,
            ghostscript_path,
        } => commands::run_convert(
            input,
            output,
            level.into(),
            embed_fonts,
            compress,
            color_profile,
            title,
            author,
            subject,
            creator,
            ghostscript_path,
        ),
        Commands::Info { input, ghostscript_path } => commands::run_info(input, ghostscript_path),
    };

    if let Err(ref e) = result {
        eprintln!("Error: {}", e);
        std::process::exit(1);
    }

    Ok(())
}
